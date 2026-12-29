package com.yesilim.agent.gap;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Eksik test analizinin girdileri. Varsayılanlar, ajanın {@code ai-agent/} klasöründen çalıştırıldığı ve backend'in
 * {@code mvn verify} ile raporlarını ürettiği yerel düzene göredir; CI aynı yerlere indirir.
 *
 * @param coverageXml  JaCoCo XML raporu (unit + entegrasyon birleşik kapsamı)
 * @param testReports  JUnit XML raporlarının klasörleri (Surefire, Failsafe); mevcut testlerin adları buradan okunur
 * @param sourceRoot   backend'in Java kaynak kökü; testsiz satırların kodu buradan alınır
 * @param maxGaps      LLM'e verilecek en fazla eksik sayısı (en önemliden başlayarak)
 */
public record GapConfig(Path coverageXml, List<Path> testReports, Path sourceRoot, int maxGaps) {

    public static final String DEFAULT_COVERAGE = "../backend/target/site/jacoco-merged/jacoco.xml";
    public static final String DEFAULT_TEST_REPORTS = "../backend/target/surefire-reports,../backend/target/failsafe-reports";
    public static final String DEFAULT_SOURCES = "../backend/src/main/java";

    public static GapConfig fromEnvironment() {
        return from(System::getenv);
    }

    public static GapConfig from(Map<String, String> values) {
        return from(values::get);
    }

    static GapConfig from(UnaryOperator<String> env) {
        List<Path> reports = Arrays.stream(value(env, "AGENT_TEST_REPORTS", DEFAULT_TEST_REPORTS).split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).map(Path::of).toList();
        return new GapConfig(
                Path.of(value(env, "AGENT_COVERAGE", DEFAULT_COVERAGE)),
                reports,
                Path.of(value(env, "AGENT_SOURCES", DEFAULT_SOURCES)),
                Integer.parseInt(value(env, "AGENT_MAX_GAPS", "8")));
    }

    private static String value(UnaryOperator<String> env, String name, String fallback) {
        String value = env.apply(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
