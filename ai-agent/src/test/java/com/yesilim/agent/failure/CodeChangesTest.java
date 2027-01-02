package com.yesilim.agent.failure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class CodeChangesTest {

    @TempDir
    Path dir;

    private static CodeChanges parse(String diff) {
        return CodeChanges.parse(diff, new SecretMasker(List.of()));
    }

    @Test
    void applicationCodeComesFirstAndDocsImagesAreLeftOut() {
        CodeChanges changes = CodeChanges.read(FailureFixtures.changes(dir),
                new SecretMasker(List.of(FailureFixtures.DB_PASSWORD)));

        assertThat(changes.totalFiles()).isEqualTo(4);
        assertThat(changes.files()).extracting(CodeChange::ref, CodeChange::file, CodeChange::kind,
                        CodeChange::added, CodeChange::removed)
                .containsExactly(
                        tuple("D01",
                                "backend/src/main/java/com/yesilim/service/WateringScheduler.java", CodeChanges.MAIN, 2, 1),
                        tuple("D02",
                                "backend/src/test/java/com/yesilim/service/WateringSchedulerTest.java", CodeChanges.TEST, 1, 0));
        assertThat(changes.files().get(0).text())
                .startsWith("@@ -77,5 +77,5 @@ public class WateringScheduler {\n")
                .contains("-        return find(forecast, date).map(w -> w.precipitationMm() >= RAIN_THRESHOLD_MM)",
                        "+        return find(forecast, date).map(w -> w.precipitationMm() > RAIN_THRESHOLD_MM)")
                .doesNotContain("index 5555555", "+++ b/", "--- a/", FailureFixtures.DB_PASSWORD);
    }

    @Test
    void longDiffsAreCutPerFileAndInTotal() {
        StringBuilder diff = new StringBuilder();
        for (int f = 1; f <= 12; f++) {
            diff.append("diff --git a/src/main/A").append(f).append(".java b/src/main/A").append(f).append(".java\n")
                    .append("+++ b/src/main/A").append(f).append(".java\n@@ -1 +1,100 @@\n");
            for (int i = 0; i < 100; i++) {
                diff.append("+satır ").append(i).append('\n');
            }
        }

        CodeChanges changes = parse(diff.toString());

        assertThat(changes.totalFiles()).isEqualTo(12);
        assertThat(changes.files()).hasSize(CodeChanges.MAX_TOTAL_LINES / CodeChanges.MAX_LINES_PER_FILE);
        assertThat(changes.files().get(0).added()).as("sayılar kesilmeden önceki farktan").isEqualTo(100);
        assertThat(changes.files().get(0).text().lines()).hasSize(CodeChanges.MAX_LINES_PER_FILE + 1)
                .last().isEqualTo("… (41 satır daha)");
    }

    @Test
    void deletedFilesKeepTheirPathAndAnAddedLineLookingLikeAHeaderIsCode() {
        CodeChanges changes = parse("""
                diff --git a/src/main/Eski.java b/src/main/Eski.java
                deleted file mode 100644
                --- a/src/main/Eski.java
                +++ /dev/null
                @@ -1,2 +0,0 @@
                -class Eski {
                -}
                diff --git a/frontend/src/a.ts b/frontend/src/a.ts
                --- a/frontend/src/a.ts
                +++ b/frontend/src/a.ts
                @@ -1 +1,2 @@
                 x
                +++ y
                """);

        assertThat(changes.files()).extracting(CodeChange::file, CodeChange::added, CodeChange::removed)
                .containsExactly(tuple("src/main/Eski.java", 0, 2),
                        tuple("frontend/src/a.ts", 1, 0));
    }

    @Test
    void kindsFollowTheProjectLayout() {
        assertThat(CodeChanges.kind("backend/src/main/java/A.java")).isEqualTo(CodeChanges.MAIN);
        assertThat(CodeChanges.kind("frontend/src/pages/Login.tsx")).isEqualTo(CodeChanges.MAIN);
        assertThat(CodeChanges.kind("frontend/src/pages/Login.test.tsx")).isEqualTo(CodeChanges.TEST);
        assertThat(CodeChanges.kind("e2e-tests/src/test/java/LoginE2ETest.java")).isEqualTo(CodeChanges.TEST);
        assertThat(CodeChanges.kind(".github/workflows/ci.yml")).isEqualTo(CodeChanges.OTHER);
    }

    @Test
    void missingEmptyOrUnreadableDiffsGiveNoChanges() {
        SecretMasker masker = new SecretMasker(List.of());
        FailureFixtures.write(dir.resolve("bos.diff"), "");

        assertThat(CodeChanges.read(null, masker)).isSameAs(CodeChanges.NONE);
        assertThat(CodeChanges.read(dir.resolve("yok.diff"), masker).isEmpty()).isTrue();
        assertThat(CodeChanges.read(dir, masker).isEmpty()).as("klasör").isTrue();
        assertThat(CodeChanges.read(dir.resolve("bos.diff"), masker).totalFiles()).isZero();
        assertThat(parse("rastgele metin\n").isEmpty()).isTrue();
    }

    @Test
    void pathWithoutTheUsualPrefixIsTakenAsIs() {
        assertThat(CodeChanges.pathFromHeader("diff --git a/x y.txt b/x y.txt")).isEqualTo("x y.txt");
        assertThat(CodeChanges.pathFromHeader("diff --git tuhaf")).isEqualTo("tuhaf");
    }
}
