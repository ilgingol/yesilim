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
 *
 * <p>Bağlamın bir bütçesi vardır ({@link #SCENARIO_BUDGET}): ücretsiz LLM katmanları tek istekteki token sayısını
 * sınırlar ve aşan istek hiç yanıtlanmaz (Groq: {@code 413 rate_limit_exceeded}). Bu yüzden {@code Roller} bölümünden
 * yalnızca rol → yetki özet tablosu verilir; ayrıntı tablosu çoğunlukla arayüz kararlarıdır ve uçların rolleri zaten
 * API tablosunda işaretlidir.
 */
public final class ProjectDocs {

    /** LLM'e verilen bölümler (belgedeki {@code ## } başlıkları). */
    public static final List<String> SECTIONS = List.of(
            "Güvenlik", "Roller", "REST API", "Sulama kuralları", "Gübreleme kuralları", "Bahçıvana sor");

    /** Yalnızca ilk tablosu (özet) verilen bölümler. */
    static final List<String> SUMMARY_ONLY = List.of("Roller");

    /**
     * Senaryo bağlamının en çok uzunluğu (karakter). Belge büyüyüp bunu aşarsa birim testi kırılır; böylece bağlam
     * CI'da LLM'in istek sınırına takılmadan önce fark edilir.
     */
    public static final int SCENARIO_BUDGET = 12_000;

    private ProjectDocs() {
    }

    /** Eksik test analizinde verilen bölümler: iş kuralları ve güvenlik (API tablosu gerekmez, bağlam kısa kalır). */
    public static final List<String> RULE_SECTIONS = List.of(
            "Güvenlik", "Sulama kuralları", "Gübreleme kuralları", "Bahçıvana sor");

    public static String forScenarios(Path docs) {
        return sections(docs, SECTIONS);
    }

    public static String forGapAnalysis(Path docs) {
        return sections(docs, RULE_SECTIONS);
    }

    private static String sections(Path docs, List<String> titles) {
        String markdown = read(docs);
        return titles.stream()
                .map(title -> SUMMARY_ONLY.contains(title) ? firstTable(section(markdown, title)) : section(markdown, title))
                .collect(Collectors.joining("\n\n"));
    }

    /** Bölümün başlığı ve ilk tablosu: tablodan sonraki ilk boş satırda kesilir. */
    static String firstTable(String section) {
        int table = section.indexOf("\n|");
        if (table < 0) {
            return section;
        }
        int end = section.indexOf("\n\n", table);
        return end < 0 ? section : section.substring(0, end);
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
