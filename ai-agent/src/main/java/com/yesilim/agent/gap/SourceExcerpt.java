package com.yesilim.agent.gap;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;

/**
 * Testsiz kalan metodun kodu, satır numaralı ve işaretli: {@code ✗} hiç çalışmayan satır, {@code ◐} denenmemiş dalı
 * olan satır. Uzun metotlarda yalnızca işaretli satırların çevresi alınır (LLM'in bağlamı sınırlı).
 */
public final class SourceExcerpt {

    static final int MAX_LINES = 30;
    private static final int CONTEXT = 2;

    private SourceExcerpt() {
    }

    public static String of(Path sourceRoot, CoverageGap gap) {
        Path file = sourceRoot.resolve(gap.packageName().replace('.', '/')).resolve(gap.sourceFile());
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "(kaynak dosya bulunamadı: " + gap.sourceFile() + ")";
        }
        int first = Math.max(1, gap.firstLine() - 1);
        int last = Math.min(lines.size(), gap.lastLine());
        TreeSet<Integer> shown = new TreeSet<>();
        if (last - first + 1 <= MAX_LINES) {
            for (int nr = first; nr <= last; nr++) {
                shown.add(nr);
            }
        } else {
            TreeSet<Integer> marked = new TreeSet<>(gap.lineNumbers());
            marked.addAll(gap.branchLines());
            marked.add(gap.firstLine());
            for (int nr : marked) {
                for (int around = nr - CONTEXT; around <= nr + CONTEXT && shown.size() < MAX_LINES; around++) {
                    if (around >= first && around <= last) {
                        shown.add(around);
                    }
                }
            }
        }
        StringBuilder text = new StringBuilder();
        int previous = -1;
        for (int nr : shown) {
            if (previous > 0 && nr > previous + 1) {
                text.append("      …\n");
            }
            String mark = gap.lineNumbers().contains(nr) ? "✗" : gap.branchLines().contains(nr) ? "◐" : " ";
            text.append(String.format("%4d %s %s%n", nr, mark, lines.get(nr - 1).stripTrailing()));
            previous = nr;
        }
        return text.toString().replace("\r", "");
    }
}
