package com.yesilim.agent.gap;

import com.yesilim.agent.xml.Xml;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Mevcut testlerin adları, test sınıfına göre. JUnit XML raporlarından (Surefire, Failsafe) okunur; böylece LLM'e
 * test kodunun tamamı değil, yalnızca neyin zaten sınandığını gösteren adlar verilir.
 */
public record TestCatalog(Map<String, List<String>> testsByClass) {

    static final int MAX_RELATED = 4;
    private static final Pattern ROLE_SUFFIX = Pattern.compile("(ApiController|Controller|Service|Provider|Client)$");

    public TestCatalog {
        testsByClass = Map.copyOf(testsByClass);
    }

    public static TestCatalog read(List<Path> reportDirs) throws IOException {
        Map<String, List<String>> tests = new TreeMap<>();
        for (Path dir : reportDirs) {
            if (!Files.isDirectory(dir)) {
                continue;
            }
            List<Path> files;
            try (Stream<Path> list = Files.list(dir)) {
                files = list.filter(f -> f.getFileName().toString().matches("TEST-.*\\.xml")).sorted().toList();
            }
            for (Path file : files) {
                NodeList cases = Xml.parse(file).getElementsByTagName("testcase");
                for (int i = 0; i < cases.getLength(); i++) {
                    Element testCase = (Element) cases.item(i);
                    String cls = testCase.getAttribute("classname");
                    tests.computeIfAbsent(cls.substring(cls.lastIndexOf('.') + 1), k -> new ArrayList<>())
                            .add(testCase.getAttribute("name"));
                }
            }
        }
        return new TestCatalog(tests);
    }

    public int size() {
        return testsByClass.values().stream().mapToInt(List::size).sum();
    }

    /**
     * Bir sınıfla ilgili test sınıfları: adında sınıfın kökü geçenler. {@code CalendarService} için kök
     * {@code Calendar}'dır; {@code CalendarServiceTest} ve {@code CalendarApiIT} ikisi de gelir. Sınıfın kendi adıyla
     * başlayanlar önce gelir; LLM'in bağlamı sınırlı olduğu için en fazla {@value #MAX_RELATED} sınıf döner.
     */
    /** Sınıf adının kökü: rol eki atılır ({@code CalendarService} → {@code Calendar}). */
    public static String stem(String className) {
        String stem = ROLE_SUFFIX.matcher(className).replaceAll("");
        return stem.isEmpty() ? className : stem;
    }

    public Map<String, List<String>> relatedTo(String className) {
        String key = stem(className);
        Map<String, List<String>> related = new LinkedHashMap<>();
        testsByClass.keySet().stream()
                .filter(cls -> cls.contains(key))
                .sorted(Comparator.comparing((String cls) -> !cls.startsWith(className)).thenComparing(cls -> cls))
                .limit(MAX_RELATED)
                .forEach(cls -> related.put(cls, testsByClass.get(cls)));
        return related;
    }
}
