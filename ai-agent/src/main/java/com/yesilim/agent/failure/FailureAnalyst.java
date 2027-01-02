package com.yesilim.agent.failure;

import com.fasterxml.jackson.databind.JsonNode;
import com.yesilim.agent.llm.JsonText;
import com.yesilim.agent.llm.LlmClient;
import com.yesilim.agent.prompt.PromptLibrary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Kırılan testleri, günlük parçalarını ve bu çalıştırmadaki kod değişikliğini LLM'e verip olası nedenleri ve
 * düzeltmeleri önerttirir. Her öneri denetlenir: mesajda verilmiş bir kanıta (F01, L01, D01 …) dayanmayan ya da boş
 * olan öneri atılır; kimliği bilinmeyen kanıt atıfları silinir. Hiçbir nedenin açıklamadığı kırılan testler ayrıca raporlanır.
 */
public class FailureAnalyst {

    static final int MAX_CAUSES = 5;
    static final Set<String> CONFIDENCES = Set.of("YUKSEK", "ORTA", "DUSUK");
    static final Set<String> CATEGORIES = Set.of("KOD_HATASI", "TEST_HATASI", "DOGRULAMA", "ORTAM", "VERITABANI",
            "ZAMAN_ASIMI", "ARAYUZ_DEGISIKLIGI", "YAPILANDIRMA", "DERLEME", "KARARSIZ_TEST", FailureHints.UNKNOWN);

    private final LlmClient llm;

    public FailureAnalyst(LlmClient llm) {
        this.llm = llm;
    }

    /** Denetlenmiş nedenler, genel yorum, atılan öneri sayısı ve hiçbir nedenin açıklamadığı testler. */
    public record Result(List<FailureCause> causes, String summary, int rejected, List<String> unexplained) {
        public Result {
            causes = List.copyOf(causes);
            unexplained = List.copyOf(unexplained);
        }
    }

    public Result analyze(FailureEvidence evidence, List<String> failedStages) {
        JsonNode root = llm.completeJson(
                PromptLibrary.load("hata-analizi", Map.of("maxCauses", String.valueOf(MAX_CAUSES))),
                message(evidence, failedStages));
        Set<String> known = Stream.of(evidence.tests().stream().map(FailedTest::ref),
                evidence.logs().stream().map(LogExcerpt::ref),
                evidence.changes().files().stream().map(CodeChange::ref))
                .flatMap(s -> s).collect(Collectors.toSet());
        List<FailureCause> causes = new ArrayList<>();
        int rejected = 0;
        for (JsonNode node : JsonText.requireArray(root, "causes")) {
            Set<String> refs = new LinkedHashSet<>();
            node.path("refs").forEach(r -> {
                String ref = r.asText("").trim();
                if (known.contains(ref)) {
                    refs.add(ref);
                }
            });
            String title = node.path("title").asText("").trim();
            String explanation = node.path("explanation").asText("").trim();
            if (refs.isEmpty() || title.isEmpty() && explanation.isEmpty() || causes.size() >= MAX_CAUSES) {
                rejected++;
                continue;
            }
            String category = node.path("category").asText("").trim();
            String confidence = node.path("confidence").asText("").trim();
            causes.add(new FailureCause(List.copyOf(refs),
                    CATEGORIES.contains(category) ? category : FailureHints.UNKNOWN,
                    CONFIDENCES.contains(confidence) ? confidence : "DUSUK",
                    title, explanation, node.path("fix").asText("").trim(), node.path("where").asText("").trim()));
        }
        causes.sort(Comparator.comparingInt(FailureCause::rank));
        Set<String> explained = causes.stream().flatMap(c -> c.refs().stream()).collect(Collectors.toSet());
        List<String> unexplained = evidence.tests().stream().map(FailedTest::ref).filter(r -> !explained.contains(r))
                .toList();
        return new Result(causes, root.path("summary").asText("").trim(), rejected, unexplained);
    }

    static String message(FailureEvidence evidence, List<String> failedStages) {
        StringBuilder text = new StringBuilder("# Pipeline\n\n");
        text.append(failedStages.isEmpty() ? "Kırılan aşama bilgisi yok (yerel çalıştırma)."
                : "Kırılan aşamalar: " + String.join(", ", failedStages) + ".").append('\n');
        appendChanges(text, evidence.changes());
        text.append("\n# Kırılan testler\n");
        if (evidence.tests().isEmpty()) {
            text.append("\nTest raporlarında kırılan test yok (hata derleme, kalite kapısı ya da ortam aşamasında olabilir).\n");
        }
        for (FailedTest test : evidence.tests()) {
            text.append("\n## ").append(test.ref()).append(" · ").append(test.className()).append('.').append(test.name())
                    .append(" (").append(test.stage()).append(", ")
                    .append(test.error() ? "beklenmeyen istisna" : "doğrulama tutmadı")
                    .append(", kural tabanlı ilk bakış: ").append(FailureHints.classify(test)).append(")\n\n")
                    .append("Mesaj: ").append(test.message()).append("\n\n```\n").append(test.detail()).append("\n```\n");
        }
        if (evidence.totalFailed() > evidence.tests().size()) {
            text.append("\n(").append(evidence.totalFailed() - evidence.tests().size())
                    .append(" kırılan test daha var; yer kazanmak için listelenmedi.)\n");
        }
        text.append("\n# Günlüklerden hata satırları\n");
        if (evidence.logs().isEmpty()) {
            text.append("\nHata satırı içeren günlük yok.\n");
        }
        for (LogExcerpt log : evidence.logs()) {
            text.append("\n## ").append(log.ref()).append(" · ").append(log.file()).append(" (").append(log.stage())
                    .append(", ").append(log.matches()).append(" hata satırı)\n\n```\n").append(log.text()).append("```\n");
        }
        return text.toString();
    }

    private static void appendChanges(StringBuilder text, CodeChanges changes) {
        text.append("\n# Bu çalıştırmadaki kod değişikliği\n");
        if (changes.isEmpty()) {
            text.append("\nKod değişikliği verilmedi ya da yalnızca belge/görsel değişti.\n");
            return;
        }
        for (CodeChange change : changes.files()) {
            text.append("\n## ").append(change.ref()).append(" · ").append(change.file()).append(" (")
                    .append(change.kind()).append(", +").append(change.added()).append(" −").append(change.removed())
                    .append(")\n\n```diff\n").append(change.text()).append("```\n");
        }
        if (changes.totalFiles() > changes.files().size()) {
            text.append("\n(").append(changes.totalFiles() - changes.files().size())
                    .append(" dosya daha değişti; belge, görsel ya da sınırı aşan dosyalar listelenmedi.)\n");
        }
    }
}
