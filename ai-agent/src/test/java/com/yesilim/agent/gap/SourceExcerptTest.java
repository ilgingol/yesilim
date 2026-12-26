package com.yesilim.agent.gap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class SourceExcerptTest {

    @TempDir
    Path dir;

    private static CoverageGap gap(int first, int last, List<Integer> missed, List<Integer> branches) {
        return new CoverageGap("G01", "com.yesilim.service", "CalendarService", "CalendarService.java", "planned",
                first, last, missed.size(), branches.size(), missed, branches);
    }

    @Test
    void shortMethodIsShownWholeWithLineNumbersAndMarks() throws Exception {
        Path root = GapFixtures.sources(dir);

        String excerpt = SourceExcerpt.of(root, gap(10, 13, List.of(12), List.of(11)));

        assertThat(excerpt.lines().toList()).containsExactly(
                "   9       kod(9);",
                "  10       kod(10);",
                "  11 ◐     kod(11);",
                "  12 ✗     kod(12);",
                "  13       kod(13);");
    }

    @Test
    void longMethodShowsOnlyTheSurroundingsOfMarkedLines() throws Exception {
        String code = IntStream.rangeClosed(1, 200).mapToObj(i -> "x(" + i + ");")
                .collect(Collectors.joining("\n", "", "\n"));
        Path root = dir.resolve("src");
        GapFixtures.write(root.resolve("com/yesilim/service/CalendarService.java"), code);

        String excerpt = SourceExcerpt.of(root, gap(10, 190, List.of(100), List.of(150)));

        assertThat(excerpt).contains("  10   x(10);", " 100 ✗ x(100);", " 150 ◐ x(150);", "      …")
                .doesNotContain("x(60);");
        assertThat(excerpt.lines().filter(l -> !l.contains("…"))).hasSizeLessThanOrEqualTo(SourceExcerpt.MAX_LINES);
    }

    @Test
    void missingSourceIsSaidPlainly() {
        assertThat(SourceExcerpt.of(dir, gap(1, 2, List.of(1), List.of())))
                .isEqualTo("(kaynak dosya bulunamadı: CalendarService.java)");
    }
}
