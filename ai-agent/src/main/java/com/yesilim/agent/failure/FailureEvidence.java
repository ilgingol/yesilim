package com.yesilim.agent.failure;

import com.yesilim.agent.xml.Xml;
import org.w3c.dom.Element;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Hata analizinin kanıtı: JUnit raporlarındaki kırılan testler, günlüklerdeki hata satırları ve bu çalıştırmadaki kod
 * değişikliği. Her şey okunurken maskelenir; LLM'e ve rapora maskelenmemiş metin gitmez.
 *
 * @param tests       kırılan testler (en fazla {@link #MAX_TESTS}; F01 …)
 * @param totalFailed bulunan kırılan test sayısı (sınırdan önce)
 * @param logs        hata satırı içeren günlükler (en fazla {@link #MAX_LOGS}; L01 …)
 * @param reportFiles okunan JUnit raporu sayısı
 * @param masked      maskelenen gizli değer sayısı
 * @param changes     bu çalıştırmadaki kod değişikliği (D01 …); fark verilmediyse boş
 */
public record FailureEvidence(List<FailedTest> tests, int totalFailed, List<LogExcerpt> logs, int reportFiles,
                              int masked, CodeChanges changes) {

    static final int MAX_TESTS = 15;
    static final int MAX_LOGS = 6;
    static final int MAX_MESSAGE = 400;
    static final int MAX_DETAIL_LINES = 15;
    static final int MAX_LOG_LINES = 40;
    static final int TAIL_LINES = 15;
    static final int CONTEXT = 2;
    static final int MAX_LINE = 300;
    private static final long MAX_LOG_BYTES = 4L * 1024 * 1024;
    private static final int MAX_DEPTH = 6;

    /** İş günlüklerinin indirildiği klasör (CI); dosya adı işin adıdır. Bu günlükler hata satırı olmasa da alınır. */
    static final String JOB_LOG_DIR = "is-gunlukleri";

    static final Pattern ERROR_LINE = Pattern.compile(
            "\\b(ERROR|FATAL|FAILURE|FAILED)\\b|Exception\\b|Error:|Caused by:|##\\[error]|npm ERR!|\\bFAIL\\b");
    private static final Pattern TIMESTAMP = Pattern.compile("^\\d{4}-\\d\\d-\\d\\dT[\\d:.]+Z ");
    private static final Pattern ANSI = Pattern.compile("\u001B\\[[0-9;]*[A-Za-z]");
    private static final Pattern PROJECT_FRAME = Pattern.compile("com\\.yesilim|Caused by:|src/|❯");

    public FailureEvidence {
        tests = List.copyOf(tests);
        logs = List.copyOf(logs);
        changes = changes == null ? CodeChanges.NONE : changes;
    }

    public FailureEvidence(List<FailedTest> tests, int totalFailed, List<LogExcerpt> logs, int reportFiles,
                           int masked) {
        this(tests, totalFailed, logs, reportFiles, masked, CodeChanges.NONE);
    }

    /** Kırılan test ya da hata satırı yoksa boştur; kod değişikliği tek başına bir hatanın kanıtı değildir. */
    public boolean isEmpty() {
        return tests.isEmpty() && logs.isEmpty();
    }

    public static FailureEvidence collect(List<Path> roots, SecretMasker masker) {
        return collect(roots, null, masker);
    }

    /** {@code changes}: {@code git diff} çıktısının dosyası; {@code null} ya da yoksa fark kullanılmaz. */
    public static FailureEvidence collect(List<Path> roots, Path changes, SecretMasker masker) {
        CodeChanges diff = CodeChanges.read(changes, masker);
        List<Found> xmlFiles = new ArrayList<>();
        List<Found> logFiles = new ArrayList<>();
        for (Path root : roots) {
            for (Path file : files(root)) {
                String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                if (name.endsWith(".xml")) {
                    xmlFiles.add(new Found(file, stageOf(root, file)));
                } else if (name.endsWith(".log")) {
                    logFiles.add(new Found(file, stageOf(root, file)));
                }
            }
        }
        Set<String> seen = new LinkedHashSet<>();
        List<FailedTest> failed = new ArrayList<>();
        int reports = 0;
        for (Found xml : xmlFiles) {
            List<FailedTest> found = failedTests(xml.file(), xml.stage(), masker);
            if (found != null) {
                reports++;
                found.stream().filter(t -> seen.add(t.stage() + '|' + t.className() + '|' + t.name())).forEach(failed::add);
            }
        }
        List<FailedTest> tests = new ArrayList<>();
        for (int i = 0; i < Math.min(failed.size(), MAX_TESTS); i++) {
            tests.add(failed.get(i).withRef(String.format(Locale.ROOT, "F%02d", i + 1)));
        }
        List<LogExcerpt> logs = new ArrayList<>();
        for (Found log : logFiles) {
            LogExcerpt excerpt = excerpt(log.file(), log.stage(), masker,
                    String.format(Locale.ROOT, "L%02d", logs.size() + 1));
            if (excerpt != null && logs.size() < MAX_LOGS) {
                logs.add(excerpt);
            }
        }
        return new FailureEvidence(tests, failed.size(), logs, reports, masker.count(), diff);
    }

    /**
     * Aşamanın adı, dosyanın yerinden çıkarılır: verilen kökün son üç parçası ve kökün altındaki yol (yerel
     * klasörler, ör. {@code e2e-tests/target/surefire-reports}, ya da CI'daki artifact adları, ör.
     * {@code unit-test-reports}). Kökün daha yukarısı (ör. projenin bulunduğu klasör) hesaba katılmaz.
     */
    static String stageOf(Path root, Path file) {
        Path base = root.normalize();
        int parts = base.getNameCount();
        String prefix = parts == 0 ? "" : base.subpath(Math.max(0, parts - 3), parts).toString();
        String below = file.equals(root) ? "" : root.relativize(file).toString();
        String path = (prefix + "/" + below).replace('\\', '/').toLowerCase(Locale.ROOT);
        if (path.contains(JOB_LOG_DIR + "/")) {
            String name = file.getFileName().toString();
            return name.endsWith(".log") ? name.substring(0, name.length() - 4) : name;
        }
        if (path.contains("agent-unit") || path.contains("ai-agent/target/surefire")) {
            return "AI Agent Unit Test";
        }
        if (path.contains("ai-agent")) {
            return "AI Agent Test";
        }
        if (path.contains("e2e")) {
            return "E2E Test (Selenium)";
        }
        if (path.contains("frontend")) {
            return "Frontend Unit Test";
        }
        if (path.contains("failsafe") || path.contains("integration")) {
            return "Integration Test";
        }
        if (path.contains("surefire") || path.contains("unit")) {
            return "Unit Test";
        }
        return "Uygulama";
    }

    private static List<Path> files(Path root) {
        if (Files.isRegularFile(root)) {
            return List.of(root);
        }
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(root, MAX_DEPTH)) {
            return walk.filter(Files::isRegularFile).sorted(Comparator.comparing(Path::toString)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** JUnit raporu değilse {@code null}. */
    private static List<FailedTest> failedTests(Path xml, String stage, SecretMasker masker) {
        Element root;
        try {
            root = Xml.parse(xml).getDocumentElement();
        } catch (IOException | RuntimeException e) {
            return null;
        }
        if (!"testsuite".equals(root.getTagName()) && !"testsuites".equals(root.getTagName())) {
            return null;
        }
        List<FailedTest> found = new ArrayList<>();
        var cases = root.getElementsByTagName("testcase");
        for (int i = 0; i < cases.getLength(); i++) {
            Element testCase = (Element) cases.item(i);
            List<Element> failures = Xml.children(testCase, "failure");
            List<Element> errors = Xml.children(testCase, "error");
            if (failures.isEmpty() && errors.isEmpty()) {
                continue;
            }
            boolean error = failures.isEmpty();
            Element problem = error ? errors.get(0) : failures.get(0);
            String className = testCase.getAttribute("classname");
            String message = withType(problem.getAttribute("message"), error ? problem.getAttribute("type") : "");
            String body = problem.getTextContent();
            found.add(new FailedTest("", stage, shortName(className),
                    testCase.getAttribute("name"), error,
                    clip(masker.mask(message.isBlank() ? firstLine(body) : message), MAX_MESSAGE),
                    masker.mask(detail(body))));
        }
        return found;
    }

    /** Yığın izinin ilk satırları ve projenin kendi satırları; kütüphane çerçeveleri atlanır. */
    static String detail(String stack) {
        List<String> lines = stack == null ? List.of() : stack.strip().lines().map(String::strip).toList();
        List<String> kept = new ArrayList<>();
        for (int i = 0; i < lines.size() && kept.size() < MAX_DETAIL_LINES; i++) {
            if (i < 3 || PROJECT_FRAME.matcher(lines.get(i)).find()) {
                kept.add(clip(lines.get(i), MAX_LINE));
            }
        }
        return String.join("\n", kept);
    }

    /** Hata satırları (çevreleriyle), ardından dosyanın sonu. İş günlükleri dışında hata satırı yoksa {@code null}. */
    static LogExcerpt excerpt(Path file, String stage, SecretMasker masker, String ref) {
        List<String> lines = readLines(file);
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (ERROR_LINE.matcher(lines.get(i)).find()) {
                matches.add(i);
            }
        }
        boolean jobLog = file.toString().replace('\\', '/').contains(JOB_LOG_DIR + "/");
        if (matches.isEmpty() && !jobLog || lines.isEmpty()) {
            return null;
        }
        int tailStart = Math.max(0, lines.size() - TAIL_LINES);
        StringBuilder text = new StringBuilder();
        int written = 0;
        int last = -1;
        for (int match : matches) {
            if (match >= tailStart || written >= MAX_LOG_LINES) {
                break;
            }
            for (int i = Math.max(last + 1, match - CONTEXT); i <= Math.min(match + CONTEXT, tailStart - 1); i++) {
                if (last >= 0 && i > last + 1) {
                    text.append("…\n");
                }
                text.append(clip(lines.get(i), MAX_LINE)).append('\n');
                last = i;
                written++;
            }
        }
        if (last >= 0 && tailStart > last + 1) {
            text.append("… (dosyanın sonu)\n");
        }
        for (int i = Math.max(tailStart, last + 1); i < lines.size(); i++) {
            text.append(clip(lines.get(i), MAX_LINE)).append('\n');
        }
        return new LogExcerpt(ref, stage, file.getFileName().toString(), matches.size(),
                masker.mask(text.toString()));
    }

    private static List<String> readLines(Path file) {
        try {
            // Bozuk UTF-8 baytları hata vermez, yerine geçici karakter konur; büyük günlüklerin yalnızca sonu okunur.
            byte[] all = Files.readAllBytes(file);
            int start = (int) Math.max(0, all.length - MAX_LOG_BYTES);
            String text = new String(all, start, all.length - start, StandardCharsets.UTF_8);
            return text.lines().map(l -> ANSI.matcher(TIMESTAMP.matcher(l).replaceFirst("")).replaceAll(""))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Beklenmeyen istisnanın türü mesajda yoksa başına eklenir: "NullPointerException: Cannot invoke …". */
    static String withType(String message, String type) {
        String simple = type == null ? "" : type.substring(type.lastIndexOf('.') + 1).strip();
        return simple.isEmpty() || message.isBlank() || message.contains(simple) ? message : simple + ": " + message;
    }

    /** Java sınıfı paketsiz ({@code CalendarServiceTest}); Vitest'in dosya yolu yalnızca dosya adı olarak. */
    static String shortName(String className) {
        int slash = className.lastIndexOf('/');
        return slash >= 0 ? className.substring(slash + 1) : className.substring(className.lastIndexOf('.') + 1);
    }

    private static String firstLine(String text) {
        return text == null ? "" : text.strip().lines().findFirst().orElse("");
    }

    private record Found(Path file, String stage) {
    }

    static String clip(String text, int max) {
        String flat = text == null ? "" : text.strip();
        return flat.length() <= max ? flat : flat.substring(0, max - 1) + "…";
    }
}
