package com.yesilim.agent.failure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class FailureEvidenceTest {

    @TempDir
    Path dir;

    @Test
    void collectsFailedTestsFromEveryStageAndIgnoresOtherFiles() {
        FailureEvidence evidence = FailureFixtures.collect(dir);

        assertThat(evidence.tests()).extracting(FailedTest::ref, FailedTest::stage, FailedTest::className,
                FailedTest::name, FailedTest::error).containsExactly(
                tuple("F01", "Frontend Unit Test", "LoginPage.test.tsx", "LoginPage > shows two tabs", false),
                tuple("F02", "Integration Test", "PlantApiIT", "createsPlant", true),
                tuple("F03", "Unit Test", "CalendarServiceTest", "plannedSkipsPastDays", false));
        assertThat(evidence.totalFailed()).isEqualTo(3);
        assertThat(evidence.reportFiles()).as("JaCoCo raporu ve bozuk XML JUnit raporu sayılmaz").isEqualTo(3);
        assertThat(evidence.isEmpty()).isFalse();
    }

    @Test
    void keepsTheMessageAndOnlyTheUsefulPartOfTheStack() {
        List<FailedTest> tests = FailureFixtures.collect(dir).tests();

        assertThat(tests.get(2).message()).isEqualTo("expected: 3 but was: 2");
        assertThat(tests.get(2).detail()).isEqualTo("""
                org.opentest4j.AssertionFailedError: expected: 3 but was: 2
                at org.junit.jupiter.api.AssertionUtils.fail(AssertionUtils.java:151)
                at org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:197)
                at com.yesilim.service.CalendarServiceTest.plannedSkipsPastDays(CalendarServiceTest.java:88)""");
        assertThat(tests.get(0).message()).as("mesaj özelliği yoksa ilk satır")
                .isEqualTo("TestingLibraryElementError: Unable to find role=\"tab\" and name \"Yönetici\"");
        assertThat(tests.get(0).detail()).endsWith("❯ src/pages/LoginPage.test.tsx:42:10");
    }

    @Test
    void masksSecretsBeforeAnythingLeavesTheCollector() {
        FailureEvidence evidence = FailureFixtures.collect(dir);

        String everything = evidence.tests().stream().map(t -> t.message() + t.detail()).collect(Collectors.joining())
                + evidence.logs().stream().map(LogExcerpt::text).collect(Collectors.joining());
        assertThat(everything).doesNotContain(FailureFixtures.DB_PASSWORD, FailureFixtures.TOKEN)
                .contains("postgresql://yesilim:***@localhost", "Bearer ***");
        assertThat(evidence.masked()).isEqualTo(2);
    }

    @Test
    void takesErrorLinesWithTheirSurroundingsAndTheEndOfEachLog() {
        List<LogExcerpt> logs = FailureFixtures.collect(dir).logs();

        assertThat(logs).extracting(LogExcerpt::ref, LogExcerpt::stage, LogExcerpt::file, LogExcerpt::matches)
                .as("hata satırı olmayan günlük alınmaz; iş günlüğü yine de alınır")
                .containsExactly(tuple("L01", "E2E Test (Selenium)", "app.log", 2), tuple("L02", "Build", "Build.log", 0));
        assertThat(logs.get(0).text()).contains("POST /api/auth/giris", "IllegalStateException: plant without owner",
                "Shutting down").doesNotContain("Started YesilimApplication");
        assertThat(logs.get(1).text()).as("zaman damgası ve renk kodları silinir")
                .isEqualTo("mvn -B package\nProcess completed with exit code 1.\n");
    }

    @Test
    void longLogsAreShortenedAroundTheErrorsWithGapsMarked() {
        String log = IntStream.range(0, 100).mapToObj(i -> switch (i) {
            case 10 -> "ERROR ilk hata";
            case 50 -> "Caused by: ikinci hata " + "x".repeat(400);
            default -> "satır " + i;
        }).collect(Collectors.joining("\n"));
        FailureFixtures.write(dir.resolve("uzun.log"), log);

        LogExcerpt excerpt = FailureEvidence.excerpt(dir.resolve("uzun.log"), "Uygulama", new SecretMasker(List.of()), "L01");

        assertThat(excerpt.matches()).isEqualTo(2);
        assertThat(excerpt.text()).startsWith("satır 8\nsatır 9\nERROR ilk hata\nsatır 11\nsatır 12\n…\nsatır 48\n")
                .contains("… (dosyanın sonu)\nsatır 85\n").endsWith("satır 99\n").doesNotContain("satır 30");
        assertThat(excerpt.text().lines()).allSatisfy(line -> assertThat(line).hasSizeLessThanOrEqualTo(300));
    }

    @Test
    void reportsAtMostFifteenTestsAndCountsEachTestOnce() {
        String cases = IntStream.rangeClosed(1, 20).mapToObj(i -> "<testcase classname=\"com.yesilim.A\" name=\"t" + i
                + "\"><failure message=\"m\"/></testcase>").collect(Collectors.joining());
        FailureFixtures.write(dir.resolve("unit-test-reports/TEST-A.xml"), "<testsuite>" + cases + "</testsuite>");
        FailureFixtures.write(dir.resolve("unit-test-reports/TEST-A-kopya.xml"), "<testsuite>" + cases + "</testsuite>");

        FailureEvidence evidence = FailureEvidence.collect(List.of(dir), new SecretMasker(List.of()));

        assertThat(evidence.tests()).hasSize(FailureEvidence.MAX_TESTS);
        assertThat(evidence.tests().get(14).ref()).isEqualTo("F15");
        assertThat(evidence.totalFailed()).isEqualTo(20);
        assertThat(evidence.reportFiles()).isEqualTo(2);
    }

    @Test
    void missingEvidenceIsSimplyEmpty() {
        FailureEvidence evidence = FailureEvidence.collect(List.of(dir.resolve("yok"), dir.resolve("yok.log")),
                new SecretMasker(List.of()));

        assertThat(evidence.isEmpty()).isTrue();
        assertThat(evidence.reportFiles()).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "../backend/target/surefire-reports   | TEST-a.xml                            | Unit Test",
        "../backend/target/failsafe-reports   | TEST-a.xml                            | Integration Test",
        "../e2e-tests/target/surefire-reports | TEST-a.xml                            | E2E Test (Selenium)",
        "../frontend/test-results             | junit.xml                             | Frontend Unit Test",
        "../ai-agent/target/surefire-reports  | TEST-a.xml                            | AI Agent Unit Test",
        "kanit                                | agent-unit-test-reports/TEST-a.xml    | AI Agent Unit Test",
        "kanit                                | ai-agent-app-log/app.log              | AI Agent Test",
        "kanit                                | is-gunlukleri/E2E Test (Selenium).log | E2E Test (Selenium)",
        "kanit                                | integration-test-reports/TEST-a.xml   | Integration Test",
        "/ev/ai-agent/e2e/x/y/kanit           | unit-test-reports/TEST-a.xml          | Unit Test",
        "../backend/app.log                   |                                       | Uygulama"
    })
    void namesTheStageFromWhereTheFileWasFound(String root, String below, String stage) {
        Path base = Path.of(root);

        assertThat(FailureEvidence.stageOf(base, below == null ? base : base.resolve(below))).isEqualTo(stage);
    }

    @Test
    void shortensClassNames() {
        assertThat(FailureEvidence.shortName("com.yesilim.service.CalendarServiceTest")).isEqualTo("CalendarServiceTest");
        assertThat(FailureEvidence.shortName("src/pages/LoginPage.test.tsx")).isEqualTo("LoginPage.test.tsx");
        assertThat(FailureEvidence.clip("abcdef", 4)).isEqualTo("abc…");
    }

    @Test
    void namesTheExceptionTypeWhenTheMessageDoesNot() {
        assertThat(FailureEvidence.withType("Cannot invoke \"getId()\"", "java.lang.NullPointerException"))
                .isEqualTo("NullPointerException: Cannot invoke \"getId()\"");
        assertThat(FailureEvidence.withType("PSQLException: tablo yok", "org.postgresql.util.PSQLException"))
                .isEqualTo("PSQLException: tablo yok");
        assertThat(FailureEvidence.withType("mesaj", "")).isEqualTo("mesaj");
        assertThat(FailureEvidence.withType("", "java.lang.IllegalStateException")).isEmpty();
    }
}
