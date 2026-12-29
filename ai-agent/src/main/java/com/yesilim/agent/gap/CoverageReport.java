package com.yesilim.agent.gap;

import com.yesilim.agent.xml.Xml;
import org.w3c.dom.Element;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * JaCoCo XML raporunun ajan için özeti: toplam kapsam ve testsiz kalan metotlar, en önemliden başlayarak.
 *
 * <p>Satır bilgisi kaynak dosya düzeyinde tutulur; bir metodun aralığı, ilk satırından aynı dosyadaki bir sonraki
 * metodun ilk satırına kadardır. Lambda'lar ayrı metot sayılmaz, içinde bulundukları metoda aittir.</p>
 *
 * <p>Dışarıda bırakılanlar: veri taşıyan ve çerçeve ayarı olan paketler ({@code dto}, {@code config},
 * {@code repository}), uygulamanın başlangıç sınıfı ve tek satırlık erişim metotları (get/set). Bunlar için test
 * önermek gürültü olur; iş mantığına odaklanılır.</p>
 */
public record CoverageReport(int lineMissed, int lineCovered, int branchMissed, int branchCovered, List<CoverageGap> gaps) {

    private static final Pattern EXCLUDED_PACKAGE = Pattern.compile(".*\\.(dto|config|repository)(\\..*)?");
    private static final Pattern ACCESSOR = Pattern.compile("(get|set|is)[A-Z].*");

    public CoverageReport {
        gaps = List.copyOf(gaps);
    }

    public static CoverageReport parse(Path xml) throws IOException {
        Element report = Xml.parse(xml).getDocumentElement();
        Map<String, int[]> totals = counters(report);
        List<CoverageGap> gaps = new ArrayList<>();
        for (Element pkg : Xml.children(report, "package")) {
            String packageName = pkg.getAttribute("name").replace('/', '.');
            if (!EXCLUDED_PACKAGE.matcher(packageName).matches()) {
                gaps.addAll(gapsIn(pkg, packageName));
            }
        }
        gaps.sort(Comparator.comparingInt(CoverageGap::weight).reversed().thenComparing(CoverageGap::displayName));
        int[] lines = totals.getOrDefault("LINE", new int[2]);
        int[] branches = totals.getOrDefault("BRANCH", new int[2]);
        return new CoverageReport(lines[0], lines[1], branches[0], branches[1], gaps);
    }

    public double linePercent() {
        return percent(lineMissed, lineCovered);
    }

    public double branchPercent() {
        return percent(branchMissed, branchCovered);
    }

    /** En önemli {@code max} eksik, G01'den başlayan kimliklerle. */
    public List<CoverageGap> top(int max) {
        List<CoverageGap> result = new ArrayList<>();
        for (int i = 0; i < Math.min(max, gaps.size()); i++) {
            result.add(gaps.get(i).withRef(String.format("G%02d", i + 1)));
        }
        return result;
    }

    private static List<CoverageGap> gapsIn(Element pkg, String packageName) {
        List<CoverageGap> result = new ArrayList<>();
        List<Element> classes = Xml.children(pkg, "class");
        for (Element sourceFile : Xml.children(pkg, "sourcefile")) {
            String fileName = sourceFile.getAttribute("name");
            TreeMap<Integer, int[]> lines = new TreeMap<>();
            for (Element line : Xml.children(sourceFile, "line")) {
                lines.put(Xml.intAttr(line, "nr"), new int[] {
                    Xml.intAttr(line, "mi"), Xml.intAttr(line, "ci"), Xml.intAttr(line, "mb")});
            }
            if (lines.isEmpty()) {
                continue;
            }
            List<Element> methods = new ArrayList<>();
            TreeSet<Integer> starts = new TreeSet<>();
            for (Element cls : classes) {
                if (fileName.equals(cls.getAttribute("sourcefilename")) && !isApplication(cls)) {
                    for (Element method : Xml.children(cls, "method")) {
                        if (!method.getAttribute("name").startsWith("lambda$") && Xml.intAttr(method, "line") > 0) {
                            methods.add(method);
                            starts.add(Xml.intAttr(method, "line"));
                        }
                    }
                }
            }
            for (Element method : methods) {
                CoverageGap gap = gapOf(packageName, fileName, method, starts, lines);
                if (gap != null) {
                    result.add(gap);
                }
            }
        }
        return result;
    }

    private static CoverageGap gapOf(String packageName, String fileName, Element method, TreeSet<Integer> starts,
                                     TreeMap<Integer, int[]> lines) {
        String name = method.getAttribute("name");
        int first = Xml.intAttr(method, "line");
        Integer next = starts.higher(first);
        int last = next == null ? lines.lastKey() : next - 1;
        List<Integer> missed = new ArrayList<>();
        List<Integer> branches = new ArrayList<>();
        int missedBranches = 0;
        Map<Integer, int[]> range = lines.subMap(first, true, last, true);
        for (Map.Entry<Integer, int[]> line : range.entrySet()) {
            int[] counts = line.getValue();
            if (counts[0] > 0 && counts[1] == 0) {
                missed.add(line.getKey());
            }
            if (counts[2] > 0) {
                branches.add(line.getKey());
                missedBranches += counts[2];
            }
        }
        if (missed.isEmpty() && missedBranches == 0 || isTrivial(name, missedBranches, range.size())) {
            return null;
        }
        String className = ((Element) method.getParentNode()).getAttribute("name");
        className = className.substring(className.lastIndexOf('/') + 1);
        return new CoverageGap("", packageName, className, fileName, "<init>".equals(name) ? "(kurucu)" : name,
                first, last, missed.size(), missedBranches, missed, branches);
    }

    /**
     * Başlangıç metodu, dalsız kurucular ve en fazla iki kod satırlık erişim metotları test önerisine değmez.
     * Kod satırı, raporda komut içeren satırdır; boş satırlar ve açıklamalar sayılmaz.
     */
    private static boolean isTrivial(String name, int missedBranches, int codeLines) {
        if ("main".equals(name) || "<clinit>".equals(name)) {
            return true;
        }
        return missedBranches == 0 && ("<init>".equals(name) || ACCESSOR.matcher(name).matches() && codeLines <= 2);
    }

    private static boolean isApplication(Element cls) {
        return cls.getAttribute("name").endsWith("Application");
    }

    private static Map<String, int[]> counters(Element element) {
        Map<String, int[]> result = new TreeMap<>();
        for (Element counter : Xml.children(element, "counter")) {
            result.put(counter.getAttribute("type"), new int[] {Xml.intAttr(counter, "missed"), Xml.intAttr(counter, "covered")});
        }
        return result;
    }

    private static double percent(int missed, int covered) {
        int total = missed + covered;
        return total == 0 ? 100.0 : 100.0 * covered / total;
    }
}
