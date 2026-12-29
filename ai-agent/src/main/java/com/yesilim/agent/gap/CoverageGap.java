package com.yesilim.agent.gap;

import java.util.List;

/**
 * Testlerin hiç çalıştırmadığı satırları ya da hiç denemediği dalları olan bir metot.
 *
 * @param ref            raporda ve LLM mesajında kullanılan kimlik (G01, G02 …); ayıklanmadan önce boş
 * @param packageName    paket ({@code com.yesilim.service})
 * @param className      sınıf adı; iç sınıflar {@code Dış$İç} biçiminde
 * @param sourceFile     kaynak dosya adı
 * @param method         metot adı
 * @param firstLine      metodun ilk satırı
 * @param lastLine       metodun son satırı (aynı dosyadaki bir sonraki metottan önceki satır)
 * @param missedLines    testlerin hiç çalıştırmadığı satır sayısı
 * @param missedBranches testlerin hiç denemediği dal sayısı
 * @param lineNumbers    hiç çalışmayan satırların numaraları
 * @param branchLines    denenmemiş dalı olan satırların numaraları
 */
public record CoverageGap(
        String ref,
        String packageName,
        String className,
        String sourceFile,
        String method,
        int firstLine,
        int lastLine,
        int missedLines,
        int missedBranches,
        List<Integer> lineNumbers,
        List<Integer> branchLines) {

    public CoverageGap {
        lineNumbers = List.copyOf(lineNumbers);
        branchLines = List.copyOf(branchLines);
    }

    /** Sıralama ölçüsü: denenmemiş bir dal, çalışmayan bir satırdan daha çok şey söyler (bir koşul hiç sınanmamış). */
    public int weight() {
        return missedBranches * 2 + missedLines;
    }

    /** {@code CalendarService.planned} gibi okunur ad; iç sınıflarda {@code $} yerine nokta. */
    public String displayName() {
        return className.replace('$', '.') + "." + method;
    }

    /** İç sınıfsa dıştaki sınıf; testler genelde dış sınıfın adını taşır. */
    public String outerClass() {
        int inner = className.indexOf('$');
        return inner < 0 ? className : className.substring(0, inner);
    }

    public CoverageGap withRef(String newRef) {
        return new CoverageGap(newRef, packageName, className, sourceFile, method, firstLine, lastLine, missedLines,
                missedBranches, lineNumbers, branchLines);
    }
}
