package com.yesilim.agent.gap;

import com.yesilim.agent.xml.Xml;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CoverageReportTest {

    @TempDir
    Path dir;

    @Test
    void readsTotalsOfTheWholeReport() throws Exception {
        CoverageReport report = CoverageReport.parse(GapFixtures.coverage(dir));

        assertThat(report.lineMissed()).isEqualTo(10);
        assertThat(report.lineCovered()).isEqualTo(90);
        assertThat(report.linePercent()).isEqualTo(90.0);
        assertThat(report.branchPercent()).isEqualTo(80.0);
    }

    @Test
    void findsMethodsWithMissedLinesOrBranchesMostImportantFirst() throws Exception {
        List<CoverageGap> gaps = CoverageReport.parse(GapFixtures.coverage(dir)).gaps();

        assertThat(gaps).extracting(CoverageGap::displayName)
                .containsExactly("CalendarService.planned", "CalendarService.Cache.put", "CurrentUser.(kurucu)",
                        "CurrentUser.id");
        CoverageGap planned = gaps.get(0);
        assertThat(planned.packageName()).isEqualTo("com.yesilim.service");
        assertThat(planned.sourceFile()).isEqualTo("CalendarService.java");
        assertThat(planned.firstLine()).isEqualTo(10);
        assertThat(planned.lastLine()).isEqualTo(19);
        assertThat(planned.weight()).isEqualTo(8);
    }

    @Test
    void lambdaBelongsToTheMethodItIsWrittenIn() throws Exception {
        CoverageGap planned = CoverageReport.parse(GapFixtures.coverage(dir)).gaps().get(0);

        assertThat(planned.lineNumbers()).containsExactly(12, 14);
        assertThat(planned.branchLines()).containsExactly(11, 14);
        assertThat(planned.missedLines()).isEqualTo(2);
        assertThat(planned.missedBranches()).isEqualTo(3);
    }

    @Test
    void lastMethodOfFileRunsToItsLastLineAndInnerClassKeepsItsOuterName() throws Exception {
        CoverageGap put = CoverageReport.parse(GapFixtures.coverage(dir)).gaps().get(1);

        assertThat(put.className()).isEqualTo("CalendarService$Cache");
        assertThat(put.outerClass()).isEqualTo("CalendarService");
        assertThat(put.lastLine()).isEqualTo(26);
        assertThat(put.lineNumbers()).containsExactly(26);
    }

    @Test
    void leavesOutDataHoldersAccessorsBranchlessConstructorsAndStartup() throws Exception {
        List<CoverageGap> gaps = CoverageReport.parse(GapFixtures.coverage(dir)).gaps();

        assertThat(gaps).extracting(CoverageGap::method).doesNotContain("getName", "main", "from");
        assertThat(gaps).extracting(CoverageGap::packageName).doesNotContain("com.yesilim.dto.response", "com.yesilim");
        assertThat(gaps).filteredOn(g -> g.className().equals("CalendarService")).extracting(CoverageGap::method)
                .containsExactly("planned");
    }

    @Test
    void topGivesReferencesInOrderAndRespectsTheLimit() throws Exception {
        CoverageReport report = CoverageReport.parse(GapFixtures.coverage(dir));

        assertThat(report.top(2)).extracting(CoverageGap::ref).containsExactly("G01", "G02");
        assertThat(report.top(10)).hasSize(4);
        assertThat(report.gaps()).allSatisfy(g -> assertThat(g.ref()).isEmpty());
    }

    @Test
    void fullyCoveredCodeHasNoGaps() throws Exception {
        CoverageReport report = CoverageReport.parse(GapFixtures.write(dir.resolve("tam.xml"), GapFixtures.FULLY_COVERED));

        assertThat(report.gaps()).isEmpty();
        assertThat(report.linePercent()).isEqualTo(100.0);
    }

    @Test
    void emptyReportCountsAsFullyCovered() throws Exception {
        CoverageReport report = CoverageReport.parse(GapFixtures.write(dir.resolve("bos.xml"), "<report name=\"x\"/>"));

        assertThat(report.linePercent()).isEqualTo(100.0);
        assertThat(report.branchPercent()).isEqualTo(100.0);
    }

    @Test
    void doesNotLoadExternalEntities() throws Exception {
        Path secret = GapFixtures.write(dir.resolve("gizli.txt"), "GIZLI-ICERIK");
        String xml = "<?xml version=\"1.0\"?>\n<!DOCTYPE report [<!ENTITY x SYSTEM \"" + secret.toUri() + "\">]>\n"
                + "<report name=\"r\">&x;</report>";
        Path file = GapFixtures.write(dir.resolve("xxe.xml"), xml);

        // Güvenli iki sonuç var: ayrıştırıcı reddeder ya da varlığı çözmeden okur. Dosyanın içeriği asla gelmez.
        String seen;
        try {
            seen = Xml.parse(file).getDocumentElement().getTextContent();
        } catch (java.io.IOException e) {
            seen = String.valueOf(e.getMessage());
        }
        assertThat(seen).doesNotContain("GIZLI-ICERIK");
    }

    @Test
    void missingReportIsReportedAsMissingFile() {
        assertThatThrownBy(() -> CoverageReport.parse(dir.resolve("yok.xml"))).isInstanceOf(NoSuchFileException.class);
    }

    @Test
    void brokenReportIsAnIoErrorWithTheFileName() throws Exception {
        Path broken = GapFixtures.write(dir.resolve("bozuk.xml"), "<report");

        assertThatThrownBy(() -> CoverageReport.parse(broken)).hasMessageContaining("bozuk.xml");
    }
}
