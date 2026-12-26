package com.yesilim.agent.failure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class FailureHintsTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "[ERROR] COMPILATION ERROR : cannot find symbol                    | DERLEME",
        "src/App.tsx(3,1): error TS2304: Cannot find name x                  | DERLEME",
        "java.net.ConnectException: Connection refused                     | ORTAM",
        "Could not find a valid Docker environment                         | ORTAM",
        "PSQLException: relation \"plant\" does not exist                  | VERITABANI",
        "FlywayValidateException: Validate failed                          | VERITABANI",
        "org.openqa.selenium.TimeoutException: Expected condition failed   | ZAMAN_ASIMI",
        "NoSuchElementException: no such element: Unable to locate element | ARAYUZ_DEGISIKLIGI",
        "TestingLibraryElementError: Unable to find role=\"tab\"           | ARAYUZ_DEGISIKLIGI",
        "You have 3 Checkstyle violations                                  | YAPILANDIRMA",
        "Coverage checks have not been met. See log for details.           | YAPILANDIRMA",
        "Rule violated for bundle yesilim: lines covered ratio is 0.78     | YAPILANDIRMA",
        "java.lang.NullPointerException: Cannot invoke \"getId()\"         | KOD_HATASI",
        "TypeError: Cannot read properties of undefined                    | KOD_HATASI",
        "AssertionFailedError: expected: 3 but was: 2                      | DOGRULAMA",
        "Süre doldu                                                        | BILINMIYOR"
    })
    void recognisesWellKnownFailureSignatures(String text, String category) {
        assertThat(FailureHints.classify(text)).isEqualTo(category);
    }

    @Test
    void emptyTextIsUnknownAndEveryCategoryHasATurkishLabel() {
        assertThat(FailureHints.classify((String) null)).isEqualTo(FailureHints.UNKNOWN);
        assertThat(FailureHints.classify(" ")).isEqualTo(FailureHints.UNKNOWN);
        assertThat(FailureAnalyst.CATEGORIES).allSatisfy(c -> assertThat(FailureHints.label(c)).isNotBlank());
        assertThat(FailureHints.label("KOD_HATASI")).isEqualTo("Kod hatası");
        assertThat(FailureHints.label("BAMBASKA")).isEqualTo("Belirsiz");
    }

    @Test
    void classifiesATestByItsMessageAndStack() {
        FailedTest test = new FailedTest("F01", "Unit Test", "A", "b", true, "Beklenmeyen durum",
                "java.lang.IllegalStateException: sahipsiz bitki");

        assertThat(FailureHints.classify(test)).isEqualTo("KOD_HATASI");
    }
}
