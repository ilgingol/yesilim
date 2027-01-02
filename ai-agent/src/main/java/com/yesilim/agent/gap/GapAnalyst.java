package com.yesilim.agent.gap;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.agent.llm.JsonText;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.llm.LlmException;
import com.yesilim.agent.prompt.PromptLibrary;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Testsiz kalan metotları, kodlarını ve ilgili mevcut testlerin adlarını LLM'e verip eksik test durumlarını
 * önerttirir. LLM'in her önerisi denetlenir: mesajda verilmiş bir eksiğe dayanmayan, boş, sınırı aşan ya da önerdiği
 * test o eksiğin sınıfına ait olmayan öneriler atılır ve sayısı raporlanır. Böylece rapor yalnızca kapsam raporunda
 * kanıtı olan önerileri içerir. (Küçük yerel modellerle yapılan denemede bir öneri doğru kimliği taşıyıp başka bir
 * sınıfın testini önerdi; son kural bunun için var.)
 */
public class GapAnalyst {

    static final int MAX_FINDINGS = 12;
    static final int MAX_PER_GAP = 2;
    static final int MAX_TESTS_LISTED = 15;
    static final Set<String> PRIORITIES = Set.of("YUKSEK", "ORTA", "DUSUK");
    static final Set<String> TECHNIQUES = Set.of(
            "SINIR_DEGER", "DENKLIK_SINIFI", "KARAR_TABLOSU", "DURUM_GECISI", "HATA_DURUMU", "DIGER");

    private final LlmClient llm;

    public GapAnalyst(LlmClient llm) {
        this.llm = llm;
    }

    /** LLM'in değerlendirmesi: denetlenmiş öneriler, genel yorum ve atılan öneri sayısı. */
    public record Result(List<GapFinding> findings, String summary, int rejected) {
        public Result {
            findings = List.copyOf(findings);
        }
    }

    /**
     * LLM talimattaki "her eksik için en az bir öneri" kuralına her zaman uymaz (CI'da sekiz eksikten yalnızca birine
     * öneri yazdığı oldu). Önerisiz eksik kalırsa istek bir kez, yalnızca o eksikler istenerek yinelenir; ikinci yanıttan
     * yalnızca o eksiklere ait öneriler alınır. İkinci istek başarısız olursa ilk yanıtın önerileriyle devam edilir.
     */
    public Result analyze(List<CoverageGap> gaps, TestCatalog tests, Path sourceRoot, String rules) {
        String message = message(gaps, tests, sourceRoot, rules);
        String system = PromptLibrary.load("eksik-test", Map.of("maxFindings", String.valueOf(MAX_FINDINGS)));
        JsonNode root = llm.completeJson(system, message);
        Map<String, CoverageGap> byRef = gaps.stream().collect(Collectors.toMap(CoverageGap::ref, g -> g));
        Map<String, Integer> perGap = new HashMap<>();
        List<GapFinding> findings = new ArrayList<>();
        int rejected = collect(root, byRef, null, perGap, findings);
        List<String> uncovered = gaps.stream().map(CoverageGap::ref).filter(ref -> !perGap.containsKey(ref)).toList();
        if (!uncovered.isEmpty() && findings.size() < MAX_FINDINGS) {
            try {
                JsonNode more = llm.completeJson(system, message + "\n\n# Ek istek\n\nÖnceki yanıtında şu eksikler için öneri "
                        + "yoktu: " + String.join(", ", uncovered) + ". Yalnızca bunlar için, kurallara uyarak öneri yaz.");
                rejected += collect(more, byRef, Set.copyOf(uncovered), perGap, findings);
            } catch (LlmException e) {
                // İlk yanıtın önerileri yeterince değerli; ek istek başarısızlığı analizi düşürmez.
            }
        }
        findings.sort(Comparator.comparingInt(GapFinding::rank).thenComparing(GapFinding::ref));
        return new Result(findings, root.path("summary").asText("").trim(), rejected);
    }

    /**
     * Yanıttaki önerileri denetleyip {@code findings}'e ekler; dayanaksız olanların sayısını döner. Ek istekte
     * ({@code only} verilmişse) yalnızca istenen eksiklerin önerileri değerlendirilir, gerisi sayılmadan atlanır:
     * ilk yanıtta zaten sayılmış olabilirler.
     */
    private static int collect(JsonNode root, Map<String, CoverageGap> byRef, Set<String> only,
                               Map<String, Integer> perGap, List<GapFinding> findings) {
        int rejected = 0;
        for (JsonNode node : JsonText.requireArray(root, "missingTests")) {
            String ref = node.path("ref").asText("").trim();
            if (only != null && !only.contains(ref)) {
                continue;
            }
            String missingCase = node.path("case").asText("").trim();
            String test = node.path("test").asText("").trim();
            boolean grounded = byRef.containsKey(ref) && !missingCase.isEmpty() && belongsTo(test, byRef.get(ref));
            if (!grounded || findings.size() >= MAX_FINDINGS || perGap.getOrDefault(ref, 0) >= MAX_PER_GAP) {
                rejected++;
                continue;
            }
            perGap.merge(ref, 1, Integer::sum);
            String priority = node.path("priority").asText("").trim();
            String technique = node.path("technique").asText("").trim();
            findings.add(new GapFinding(ref, PRIORITIES.contains(priority) ? priority : "ORTA", missingCase,
                    node.path("why").asText("").trim(), test,
                    TECHNIQUES.contains(technique) ? technique : "DIGER"));
        }
        return rejected;
    }

    /** Önerilen test (ör. {@code CalendarServiceTest.x}) eksiği olan sınıfa mı ait? Test adı verilmediyse sorun yok. */
    static boolean belongsTo(String test, CoverageGap gap) {
        if (test.isEmpty()) {
            return true;
        }
        String testClass = test.contains(".") ? test.substring(0, test.indexOf('.')) : test;
        return testClass.contains(TestCatalog.stem(gap.outerClass()));
    }

    static String message(List<CoverageGap> gaps, TestCatalog tests, Path sourceRoot, String rules) {
        StringBuilder text = new StringBuilder("# Testsiz kalan metotlar\n");
        for (CoverageGap gap : gaps) {
            text.append("\n## ").append(gap.ref()).append(" · ").append(gap.displayName())
                    .append(" (").append(gap.packageName()).append(", satır ").append(gap.firstLine()).append('–')
                    .append(gap.lastLine()).append("): ").append(gap.missedLines()).append(" satır hiç çalışmadı, ")
                    .append(gap.missedBranches()).append(" dal hiç denenmedi\n\n```java\n")
                    .append(SourceExcerpt.of(sourceRoot, gap)).append("```\n\n");
            Map<String, List<String>> related = tests.relatedTo(gap.outerClass());
            if (related.isEmpty()) {
                text.append("İlgili mevcut test sınıfı yok.\n");
            }
            related.forEach((cls, names) -> {
                List<String> shown = names.stream().limit(MAX_TESTS_LISTED).toList();
                text.append("Mevcut testler (").append(cls).append(", ").append(names.size()).append("): ")
                        .append(String.join(", ", shown)).append(names.size() > shown.size() ? ", …" : "")
                        .append('\n');
            });
        }
        return text.append("\n# İş kuralları ve güvenlik (uygulamanın belgesinden)\n\n").append(rules).toString();
    }
}
