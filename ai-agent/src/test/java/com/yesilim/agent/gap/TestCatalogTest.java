package com.yesilim.agent.gap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class TestCatalogTest {

    @TempDir
    Path dir;

    @Test
    void readsTestNamesFromUnitAndIntegrationReportsAndSkipsOtherFilesAndMissingFolders() throws Exception {
        Path reports = GapFixtures.reports(dir);

        TestCatalog catalog = TestCatalog.read(List.of(reports.resolve("unit"), reports.resolve("it"), dir.resolve("yok")));

        assertThat(catalog.size()).isEqualTo(4);
        assertThat(catalog.testsByClass()).containsOnlyKeys("CalendarServiceTest", "CalendarApiIT", "AuthApiIT");
        assertThat(catalog.testsByClass().get("CalendarServiceTest"))
                .containsExactly("overdueWateringIsMarkedOnToday", "wateringRepeatsUntilEndOfRange");
    }

    @Test
    void relatedTestsShareTheStemOfTheClassNameAndTheClassesOwnTestComesFirst() throws Exception {
        Path reports = GapFixtures.reports(dir);
        TestCatalog catalog = TestCatalog.read(List.of(reports.resolve("unit"), reports.resolve("it")));

        assertThat(catalog.relatedTo("CalendarService").keySet()).containsExactly("CalendarServiceTest", "CalendarApiIT");
        assertThat(catalog.relatedTo("AccountApiController")).isEmpty();
        assertThat(catalog.relatedTo("Auth").keySet()).containsExactly("AuthApiIT");
    }

    @Test
    void relatedTestClassesAreLimitedSoTheLlmContextStaysSmall() throws Exception {
        for (int i = 1; i <= 6; i++) {
            GapFixtures.write(dir.resolve("r/TEST-p.Plant" + i + "IT.xml"), GapFixtures.suite("p.Plant" + i + "IT", "t"));
        }
        TestCatalog catalog = TestCatalog.read(List.of(dir.resolve("r")));

        assertThat(catalog.relatedTo("PlantService")).hasSize(TestCatalog.MAX_RELATED);
    }

    @Test
    void nameMadeOnlyOfARoleSuffixIsMatchedAsItIs() throws Exception {
        GapFixtures.write(dir.resolve("r/TEST-p.ServiceTest.xml"), GapFixtures.suite("p.ServiceTest",
                IntStream.range(0, 2).mapToObj(i -> "t" + i).toArray(String[]::new)));
        TestCatalog catalog = TestCatalog.read(List.of(dir.resolve("r")));

        assertThat(catalog.relatedTo("Service").keySet()).containsExactly("ServiceTest");
    }
}
