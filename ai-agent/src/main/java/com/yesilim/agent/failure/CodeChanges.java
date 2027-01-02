package com.yesilim.agent.failure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Bu çalıştırmadaki kod değişikliği ({@code git diff} çıktısı). Bir test çoğu zaman az önce değişen kod yüzünden
 * kırılır; günlükler ve test raporu bunu göstermez, fark gösterir. Uygulama kodu önce, testler sonra gelir; belgeler,
 * görseller ve kilit dosyaları atlanır. Her şey okunurken maskelenir.
 *
 * @param files      gösterilen dosyalar (en fazla {@link #MAX_FILES}; D01 …)
 * @param totalFiles farktaki bütün dosyalar (atlananlar dahil)
 */
public record CodeChanges(List<CodeChange> files, int totalFiles) {

    public static final String MAIN = "uygulama kodu";
    public static final String TEST = "test";
    public static final String OTHER = "yapılandırma";

    static final int MAX_FILES = 8;
    static final int MAX_LINES_PER_FILE = 60;
    static final int MAX_TOTAL_LINES = 240;
    private static final long MAX_BYTES = 2L * 1024 * 1024;

    private static final Pattern SKIPPED = Pattern.compile(
            "(^|/)docs/|\\.(md|png|jpe?g|gif|svg|webp|ico|pdf)$|(^|/)package-lock\\.json$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TEST_FILE = Pattern.compile(
            "(^|/)src/test/|(Test|IT|E2ETest)\\.java$|\\.test\\.tsx?$");

    public static final CodeChanges NONE = new CodeChanges(List.of(), 0);

    public CodeChanges {
        files = List.copyOf(files);
    }

    public boolean isEmpty() {
        return files.isEmpty();
    }

    /** Fark dosyası yoksa, okunamıyorsa ya da boşsa {@link #NONE}. */
    public static CodeChanges read(Path diff, SecretMasker masker) {
        if (diff == null || !Files.isRegularFile(diff)) {
            return NONE;
        }
        try {
            if (Files.size(diff) > MAX_BYTES) {
                return NONE;
            }
            return parse(Files.readString(diff, StandardCharsets.UTF_8), masker);
        } catch (IOException | RuntimeException e) {
            return NONE;
        }
    }

    static CodeChanges parse(String diff, SecretMasker masker) {
        List<Block> blocks = new ArrayList<>();
        Block current = null;
        for (String line : diff.lines().toList()) {
            if (line.startsWith("diff --git ")) {
                current = new Block(pathFromHeader(line));
                blocks.add(current);
            } else if (current != null) {
                current.add(line);
            }
        }
        List<Block> shown = blocks.stream()
                .filter(b -> !b.binary && !SKIPPED.matcher(b.path).find() && (b.added + b.removed) > 0)
                .sorted(Comparator.comparingInt(b -> rank(b.path)))
                .toList();
        List<CodeChange> files = new ArrayList<>();
        int budget = MAX_TOTAL_LINES;
        for (Block block : shown) {
            if (files.size() >= MAX_FILES || budget <= 0) {
                break;
            }
            int limit = Math.min(MAX_LINES_PER_FILE, budget);
            List<String> kept = block.body.subList(0, Math.min(limit, block.body.size()));
            budget -= kept.size();
            StringBuilder text = new StringBuilder();
            kept.forEach(l -> text.append(FailureEvidence.clip(l, FailureEvidence.MAX_LINE)).append('\n'));
            if (block.body.size() > kept.size()) {
                text.append("… (").append(block.body.size() - kept.size()).append(" satır daha)\n");
            }
            files.add(new CodeChange(String.format(Locale.ROOT, "D%02d", files.size() + 1), block.path,
                    kind(block.path), block.added, block.removed, masker.mask(text.toString())));
        }
        return new CodeChanges(files, blocks.size());
    }

    static String kind(String path) {
        if (TEST_FILE.matcher(path).find()) {
            return TEST;
        }
        return path.contains("src/main/") || path.startsWith("frontend/src/") ? MAIN : OTHER;
    }

    private static int rank(String path) {
        return switch (kind(path)) {
            case MAIN -> 0;
            case TEST -> 1;
            default -> 2;
        };
    }

    /** {@code diff --git a/x b/x} satırından yol; yol boşluk içerirse başlığın ikinci yarısı alınır. */
    static String pathFromHeader(String header) {
        String rest = header.substring("diff --git ".length());
        int b = rest.indexOf(" b/");
        return b >= 0 ? rest.substring(b + 3) : rest;
    }

    /** Tek dosyanın farkı: başlık satırları ("index", "---", "+++") atlanır, gerisi sırayla tutulur. */
    private static final class Block {
        private String path;
        private final List<String> body = new ArrayList<>();
        private boolean binary;
        private int added;
        private int removed;

        private Block(String path) {
            this.path = path;
        }

        private void add(String line) {
            if (body.isEmpty() && line.startsWith("+++ ")) {
                if (line.startsWith("+++ b/")) {
                    path = line.substring(6);
                }
            } else if (line.startsWith("Binary files ") || line.startsWith("GIT binary patch")) {
                binary = true;
            } else if (line.startsWith("@@") || !body.isEmpty() && isBodyLine(line)) {
                body.add(line);
                if (line.startsWith("+")) {
                    added++;
                } else if (line.startsWith("-")) {
                    removed++;
                }
            }
        }

        private static boolean isBodyLine(String line) {
            return line.startsWith("+") || line.startsWith("-") || line.startsWith(" ") || line.startsWith("\\");
        }
    }
}
