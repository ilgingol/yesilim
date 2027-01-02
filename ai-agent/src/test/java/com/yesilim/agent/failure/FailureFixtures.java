package com.yesilim.agent.failure;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Hata analizi testlerinin kanıt klasörü; CI'daki düzenin aynısı (her artifact kendi klasöründe, iş günlükleri
 * {@code is-gunlukleri} altında). İçinde maskelenmesi gereken bir şifre ve bir belirteç var.
 */
final class FailureFixtures {

    static final String DB_PASSWORD = "gizli-sifre-42";
    static final String TOKEN = "abcdefghijklmnopqrstuvwxyz123456";

    private static final ObjectMapper JSON = new ObjectMapper();

    private FailureFixtures() {
    }

    static Path evidence(Path dir) {
        Path root = dir.resolve("kanit");
        write(root.resolve("unit-test-reports/TEST-com.yesilim.service.CalendarServiceTest.xml"), """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuite name="com.yesilim.service.CalendarServiceTest" tests="2" failures="1">
                  <testcase classname="com.yesilim.service.CalendarServiceTest" name="plannedSkipsPastDays">
                    <failure message="expected: 3 but was: 2" type="org.opentest4j.AssertionFailedError">\
                org.opentest4j.AssertionFailedError: expected: 3 but was: 2
                \tat org.junit.jupiter.api.AssertionUtils.fail(AssertionUtils.java:151)
                \tat org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:197)
                \tat org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:150)
                \tat org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:563)
                \tat com.yesilim.service.CalendarServiceTest.plannedSkipsPastDays(CalendarServiceTest.java:88)
                \tat java.base/java.lang.reflect.Method.invoke(Method.java:580)
                </failure>
                  </testcase>
                  <testcase classname="com.yesilim.service.CalendarServiceTest" name="wateringRepeats"/>
                </testsuite>
                """);
        write(root.resolve("integration-test-reports/TEST-com.yesilim.api.PlantApiIT.xml"), """
                <testsuite name="com.yesilim.api.PlantApiIT" tests="1" errors="1">
                  <testcase classname="com.yesilim.api.PlantApiIT" name="createsPlant">
                    <error message="org.postgresql.util.PSQLException: relation &quot;plant&quot; does not exist" \
                type="org.postgresql.util.PSQLException">org.postgresql.util.PSQLException: relation "plant" does not exist
                \tat org.postgresql.core.v3.QueryExecutorImpl.receiveErrorResponse(QueryExecutorImpl.java:2725)
                \tat com.yesilim.service.PlantService.create(PlantService.java:41)
                Caused by: java.sql.SQLException: jdbc:postgresql://yesilim:%s@localhost:5432/yesilim
                </error>
                  </testcase>
                </testsuite>
                """.formatted(DB_PASSWORD));
        write(root.resolve("frontend-test-reports/junit.xml"), """
                <testsuites name="vitest tests" tests="1" failures="1">
                  <testsuite name="src/pages/LoginPage.test.tsx" tests="1" failures="1">
                    <testcase classname="src/pages/LoginPage.test.tsx" name="LoginPage &gt; shows two tabs">
                      <failure>TestingLibraryElementError: Unable to find role="tab" and name "Yönetici"
                 ❯ src/pages/LoginPage.test.tsx:42:10</failure>
                    </testcase>
                  </testsuite>
                </testsuites>
                """);
        write(root.resolve("e2e-failure-artifacts/backend/app.log"), """
                2026-12-27 10:00:00 INFO  Started YesilimApplication in 4.2 seconds
                2026-12-27 10:00:01 INFO  GET /api/plants 200
                2026-12-27 10:00:02 INFO  POST /api/auth/giris 200
                2026-12-27 10:00:03 ERROR Request failed: Authorization: Bearer %s
                java.lang.IllegalStateException: plant without owner
                \tat com.yesilim.service.PlantService.today(PlantService.java:77)
                2026-12-27 10:00:04 INFO  GET /api/today 500
                2026-12-27 10:00:05 INFO  a
                2026-12-27 10:00:06 INFO  b
                2026-12-27 10:00:07 INFO  c
                2026-12-27 10:00:08 INFO  d
                2026-12-27 10:00:09 INFO  e
                2026-12-27 10:00:10 INFO  f
                2026-12-27 10:00:11 INFO  g
                2026-12-27 10:00:12 INFO  h
                2026-12-27 10:00:13 INFO  i
                2026-12-27 10:00:14 INFO  j
                2026-12-27 10:00:15 INFO  k
                2026-12-27 10:00:16 INFO  l
                2026-12-27 10:00:17 INFO  m
                2026-12-27 10:00:18 INFO  n
                2026-12-27 10:00:19 INFO  Shutting down
                """.formatted(TOKEN));
        write(root.resolve("e2e-failure-artifacts/e2e-artifacts/page.html"), "<html><body>ERROR</body></html>");
        write(root.resolve("is-gunlukleri/Build.log"), """
                2026-12-27T10:00:00.1234567Z \u001B[36;1mmvn -B package\u001B[0m
                2026-12-27T10:00:30.1234567Z Process completed with exit code 1.
                """);
        write(root.resolve("ai-agent-report/sakin.log"), "her şey yolunda\n");
        write(root.resolve("coverage-report/jacoco.xml"), "<report name=\"x\"/>");
        write(root.resolve("unit-test-reports/bozuk.xml"), "<testsuite");
        return root;
    }

    /**
     * Bu çalıştırmadaki kod değişikliği ({@code git diff} biçiminde): uygulama kodunda bir karşılaştırma değişmiş, bir
     * test eklenmiş, bir belge ve bir görsel de değişmiş. Değişen satırda maskelenmesi gereken şifre var.
     */
    static Path changes(Path dir) {
        Path file = dir.resolve("degisiklik.diff");
        write(file, """
                diff --git a/README.md b/README.md
                index 1111111..2222222 100644
                --- a/README.md
                +++ b/README.md
                @@ -1 +1 @@
                -Eski
                +Yeni
                diff --git a/backend/src/test/java/com/yesilim/service/WateringSchedulerTest.java \
                b/backend/src/test/java/com/yesilim/service/WateringSchedulerTest.java
                index 3333333..4444444 100644
                --- a/backend/src/test/java/com/yesilim/service/WateringSchedulerTest.java
                +++ b/backend/src/test/java/com/yesilim/service/WateringSchedulerTest.java
                @@ -10,2 +10,3 @@ class WateringSchedulerTest {
                     void a() {}
                +    void b() {}
                 }
                diff --git a/backend/src/main/java/com/yesilim/service/WateringScheduler.java \
                b/backend/src/main/java/com/yesilim/service/WateringScheduler.java
                index 5555555..6666666 100644
                --- a/backend/src/main/java/com/yesilim/service/WateringScheduler.java
                +++ b/backend/src/main/java/com/yesilim/service/WateringScheduler.java
                @@ -77,5 +77,5 @@ public class WateringScheduler {
                     private boolean rainy(List<DailyWeather> forecast, LocalDate date) {
                -        return find(forecast, date).map(w -> w.precipitationMm() >= RAIN_THRESHOLD_MM).orElse(false);
                +        return find(forecast, date).map(w -> w.precipitationMm() > RAIN_THRESHOLD_MM).orElse(false);
                     }
                +    // parola: %s
                 }
                diff --git a/docs/gorseller/bugun.png b/docs/gorseller/bugun.png
                index 7777777..8888888 100644
                Binary files a/docs/gorseller/bugun.png and b/docs/gorseller/bugun.png differ
                """.formatted(DB_PASSWORD));
        return file;
    }

    static String completion(String content) {
        return JSON.createObjectNode().set("choices", JSON.createArrayNode().add(JSON.createObjectNode()
                .set("message", JSON.createObjectNode().put("content", content)))).toString();
    }

    static FailureEvidence collect(Path dir) {
        return FailureEvidence.collect(List.of(evidence(dir)), new SecretMasker(List.of(DB_PASSWORD)));
    }

    static FailureEvidence collectWithChanges(Path dir) {
        return FailureEvidence.collect(List.of(evidence(dir)), changes(dir), new SecretMasker(List.of(DB_PASSWORD)));
    }

    static void write(Path file, String content) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
