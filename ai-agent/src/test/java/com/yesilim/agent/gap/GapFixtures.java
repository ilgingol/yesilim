package com.yesilim.agent.gap;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Testler için küçük, elle yazılmış girdiler: bir JaCoCo raporu, ona uyan kaynak dosyası, JUnit raporları ve belge.
 *
 * <p>Raporda beklenenler: {@code CalendarService.planned} (satır 10–19; 2 çalışmayan satır, 3 denenmemiş dal; 14.
 * satırdaki lambda bu metoda aittir), {@code CalendarService$Cache.put} (25–26; 1 satır, 1 dal),
 * {@code CurrentUser} kurucusu (3–4; 1 dal) ve {@code CurrentUser.id} (5–6; 1 satır). Dışarıda kalması gerekenler:
 * dalsız kurucu, tek satırlık getter, {@code dto} paketi ve uygulamanın {@code main} metodu.</p>
 */
public final class GapFixtures {

    public static final String COVERAGE = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
            <report name="Yesilim">
              <package name="com/yesilim/service">
                <class name="com/yesilim/service/CalendarService" sourcefilename="CalendarService.java">
                  <method name="&lt;init&gt;" desc="()V" line="3"/>
                  <method name="planned" desc="()V" line="10"/>
                  <method name="lambda$planned$0" desc="()V" line="14"/>
                  <method name="getName" desc="()V" line="20"/>
                </class>
                <class name="com/yesilim/service/CalendarService$Cache" sourcefilename="CalendarService.java">
                  <method name="put" desc="()V" line="25"/>
                </class>
                <sourcefile name="CalendarService.java">
                  <line nr="3" mi="2" ci="0" mb="0" cb="0"/>
                  <line nr="10" mi="0" ci="3" mb="0" cb="0"/>
                  <line nr="11" mi="0" ci="2" mb="2" cb="0"/>
                  <line nr="12" mi="3" ci="0" mb="0" cb="0"/>
                  <line nr="14" mi="1" ci="0" mb="1" cb="0"/>
                  <line nr="20" mi="1" ci="0" mb="0" cb="0"/>
                  <line nr="25" mi="0" ci="1" mb="0" cb="0"/>
                  <line nr="26" mi="1" ci="0" mb="1" cb="1"/>
                  <counter type="LINE" missed="5" covered="3"/>
                </sourcefile>
              </package>
              <package name="com/yesilim/security">
                <class name="com/yesilim/security/CurrentUser" sourcefilename="CurrentUser.java">
                  <method name="&lt;init&gt;" desc="()V" line="3"/>
                  <method name="id" desc="()V" line="5"/>
                </class>
                <sourcefile name="CurrentUser.java">
                  <line nr="3" mi="0" ci="2" mb="1" cb="1"/>
                  <line nr="5" mi="0" ci="1" mb="0" cb="0"/>
                  <line nr="6" mi="1" ci="0" mb="0" cb="0"/>
                </sourcefile>
              </package>
              <package name="com/yesilim/dto/response">
                <class name="com/yesilim/dto/response/PlantResponse" sourcefilename="PlantResponse.java">
                  <method name="from" desc="()V" line="5"/>
                </class>
                <sourcefile name="PlantResponse.java">
                  <line nr="5" mi="4" ci="0" mb="2" cb="0"/>
                </sourcefile>
              </package>
              <package name="com/yesilim">
                <class name="com/yesilim/YesilimApplication" sourcefilename="YesilimApplication.java">
                  <method name="main" desc="()V" line="8"/>
                </class>
                <sourcefile name="YesilimApplication.java">
                  <line nr="8" mi="2" ci="0" mb="0" cb="0"/>
                </sourcefile>
              </package>
              <counter type="INSTRUCTION" missed="30" covered="270"/>
              <counter type="BRANCH" missed="4" covered="16"/>
              <counter type="LINE" missed="10" covered="90"/>
            </report>
            """;

    /** Tamamı kapsanmış bir rapor: önerilecek bir şey yok. */
    public static final String FULLY_COVERED = """
            <?xml version="1.0" encoding="UTF-8"?>
            <report name="Yesilim">
              <package name="com/yesilim/service">
                <class name="com/yesilim/service/A" sourcefilename="A.java"><method name="run" desc="()V" line="3"/></class>
                <sourcefile name="A.java"><line nr="3" mi="0" ci="4" mb="0" cb="2"/></sourcefile>
              </package>
              <counter type="BRANCH" missed="0" covered="2"/>
              <counter type="LINE" missed="0" covered="1"/>
            </report>
            """;

    static final String DOCS = """
            # Mimari

            ## Güvenlik

            JWT ile kimlik doğrulama.

            ## REST API

            Bu bölüm eksik test analizine verilmez.

            ## Sulama kuralları

            Yağmur 5 mm ve üstündeyse dış mekân bitkisinin sulaması ertelenir.

            ## Gübreleme kuralları

            Gübreleme aralığı 7–180 gün.

            ## Bahçıvana sor

            Bitki başına tek açık soru.
            """;

    private GapFixtures() {
    }

    public static Path coverage(Path dir) throws IOException {
        return write(dir.resolve("jacoco.xml"), COVERAGE);
    }

    /** Kaynak kökü: {@code com/yesilim/service/CalendarService.java}, 30 satır, her satırda numarası yazılı. */
    public static Path sources(Path dir) throws IOException {
        Path root = dir.resolve("src");
        String code = IntStream.rangeClosed(1, 30).mapToObj(i -> "    kod(" + i + ");")
                .collect(Collectors.joining("\n", "", "\n"));
        write(root.resolve("com/yesilim/service/CalendarService.java"), code);
        return root;
    }

    /** İki rapor klasörü: unit (Surefire) ve entegrasyon (Failsafe). */
    public static Path reports(Path dir) throws IOException {
        Path root = dir.resolve("reports");
        write(root.resolve("unit/TEST-com.yesilim.service.CalendarServiceTest.xml"),
                suite("com.yesilim.service.CalendarServiceTest",
                        "overdueWateringIsMarkedOnToday", "wateringRepeatsUntilEndOfRange"));
        write(root.resolve("it/TEST-com.yesilim.controller.CalendarApiIT.xml"), suite("com.yesilim.controller.CalendarApiIT",
                "calendarNeedsLogin"));
        write(root.resolve("it/TEST-com.yesilim.controller.AuthApiIT.xml"), suite("com.yesilim.controller.AuthApiIT",
                "loginWorks"));
        write(root.resolve("it/notlar.txt"), "rapor değil");
        return root;
    }

    public static Path docs(Path dir) throws IOException {
        return write(dir.resolve("MIMARI.md"), DOCS);
    }

    public static String suite(String className, String... tests) {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<testsuite name=\"")
                .append(className).append("\" tests=\"").append(tests.length).append("\">\n");
        for (String test : tests) {
            xml.append("  <testcase name=\"").append(test).append("\" classname=\"").append(className)
                    .append("\" time=\"0.01\"/>\n");
        }
        return xml.append("</testsuite>\n").toString();
    }

    public static Path write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
