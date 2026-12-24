package com.yesilim.agent.prompt;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * LLM'e verilecek bağlam: uygulamanın mimari belgesinden ({@code docs/MIMARI.md}) API tablosu, roller, güvenlik ve iş
 * kuralları bölümleri. Ajan ayrı bir kopya tutmaz; belge güncellendikçe senaryolar da güncel belgeye göre üretilir.
 */
public final class ProjectDocs {

    /** LLM'e verilen bölümler (belgedeki {@code ## } başlıkları). */
    public static final List<String> SECTIONS = List.of(
            "Güvenlik", "Roller", "REST API", "Sulama kuralları", "Gübreleme kuralları", "Bahçıvana sor");

    private ProjectDocs() {
    }

    public static String forScenarios(Path docs) {
        String markdown = read(docs);
        return SECTIONS.stream().map(title -> section(markdown, title)).collect(Collectors.joining("\n\n"));
    }

    /** {@code ## başlık} satırından bir sonraki {@code ## } başlığına kadar olan bölüm. */
    static String section(String markdown, String title) {
        String heading = "## " + title + "\n";
        int start = markdown.indexOf(heading);
        if (start < 0) {
            throw new IllegalStateException("Belgede '" + title + "' bölümü yok; ajanın bağlamı eksik kalırdı");
        }
        int end = markdown.indexOf("\n## ", start + heading.length());
        return markdown.substring(start, end < 0 ? markdown.length() : end).strip();
    }

    private static String read(Path docs) {
        try {
            return Files.readString(docs, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException("Uygulama belgesi okunamadı: " + docs.toAbsolutePath(), e);
        }
    }
}
