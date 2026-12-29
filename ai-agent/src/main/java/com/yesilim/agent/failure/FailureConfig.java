package com.yesilim.agent.failure;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Hata analizinin girdileri. Kanıt dosya ve klasörleri alt klasörleriyle taranır: JUnit XML raporları (Surefire,
 * Failsafe, Vitest) ve günlükler ({@code *.log}) okunur. CI, kırılan aşamaların artifact'larını ve iş günlüklerini tek
 * bir klasöre indirip onu verir.
 *
 * @param evidence     aranacak dosya ve klasörler
 * @param failedStages pipeline'da kırılan aşamaların adları (CI verir; yerelde boş)
 */
public record FailureConfig(List<Path> evidence, List<String> failedStages) {

    public static final String DEFAULT_EVIDENCE = String.join(",",
            "../backend/target/surefire-reports", "../backend/target/failsafe-reports",
            "../e2e-tests/target/surefire-reports", "../frontend/test-results", "../backend/app.log");

    public FailureConfig {
        evidence = List.copyOf(evidence);
        failedStages = List.copyOf(failedStages);
    }

    public static FailureConfig fromEnvironment() {
        return from(System::getenv);
    }

    public static FailureConfig from(Map<String, String> values) {
        return from(values::get);
    }

    static FailureConfig from(UnaryOperator<String> env) {
        String evidence = env.apply("AGENT_EVIDENCE");
        return new FailureConfig(
                split(evidence == null || evidence.isBlank() ? DEFAULT_EVIDENCE : evidence).stream().map(Path::of).toList(),
                split(env.apply("AGENT_FAILED_STAGES")));
    }

    private static List<String> split(String value) {
        return value == null ? List.of()
                : Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
