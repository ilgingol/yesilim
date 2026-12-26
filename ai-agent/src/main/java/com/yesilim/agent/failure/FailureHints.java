package com.yesilim.agent.failure;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Kural tabanlı ilk bakış: hata metnindeki bilinen işaretlerden olası kategoriyi çıkarır. LLM olmadan da raporda
 * gösterilir; LLM'e de ipucu olarak verilir. Sıra önemlidir: önce ortam ve derleme, en son genel doğrulama hatası.
 */
public final class FailureHints {

    public static final String UNKNOWN = "BILINMIYOR";

    private static final List<Hint> HINTS = List.of(
            new Hint("DERLEME", "COMPILATION ERROR|cannot find symbol|error TS\\d+|Compilation failure"),
            new Hint("ORTAM", "Connection refused|ConnectException|UnknownHost|Could not (?:find a valid Docker|connect)"
                    + "|ContainerLaunch|Docker|Testcontainers|No space left|port is already allocated"),
            new Hint("VERITABANI", "Flyway|PSQLException|SQLException|relation \"?\\w+\"? does not exist"
                    + "|violates (?:foreign key|unique|not-null)"),
            new Hint("ZAMAN_ASIMI", "TimeoutException|timed out|Timeout|WebDriverWait"),
            new Hint("ARAYUZ_DEGISIKLIGI", "NoSuchElement|StaleElement|ElementNotInteractable|ElementClickIntercepted"
                    + "|Unable to find (?:an )?(?:element|role)|TestingLibraryElementError"),
            new Hint("YAPILANDIRMA", "Checkstyle|checkstyle|Rule violated|(?i:coverage checks have not been met)"
                    + "|Could not resolve placeholder|APPLICATION FAILED TO START"),
            new Hint("KOD_HATASI", "NullPointerException|IllegalStateException|IllegalArgumentException|ClassCastException"
                    + "|IndexOutOfBounds|UnsupportedOperationException|TypeError|ReferenceError"),
            new Hint("DOGRULAMA", "AssertionFailedError|AssertionError|ComparisonFailure|expected|Expecting"));

    private FailureHints() {
    }

    public static String classify(String text) {
        if (text == null || text.isBlank()) {
            return UNKNOWN;
        }
        return HINTS.stream().filter(h -> h.pattern().matcher(text).find()).map(Hint::category).findFirst()
                .orElse(UNKNOWN);
    }

    public static String classify(FailedTest test) {
        return classify(test.message() + "\n" + test.detail());
    }

    public static String label(String category) {
        return switch (category) {
            case "DERLEME" -> "Derleme";
            case "ORTAM" -> "Test ortamı";
            case "VERITABANI" -> "Veritabanı";
            case "ZAMAN_ASIMI" -> "Zaman aşımı";
            case "ARAYUZ_DEGISIKLIGI" -> "Arayüz değişikliği";
            case "YAPILANDIRMA" -> "Yapılandırma / kalite kapısı";
            case "KOD_HATASI" -> "Kod hatası";
            case "DOGRULAMA" -> "Beklenen sonuç tutmadı";
            case "TEST_HATASI" -> "Testin kendisi";
            case "KARARSIZ_TEST" -> "Kararsız test";
            default -> "Belirsiz";
        };
    }

    private record Hint(String category, Pattern pattern) {
        Hint(String category, String regex) {
            this(category, Pattern.compile(regex));
        }
    }
}
