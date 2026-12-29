package com.yesilim.agent.prompt;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * LLM talimatları koda gömülü değil, {@code src/main/resources/prompts/} altında ayrı Markdown dosyalarıdır
 * (Rol, Görev, Bağlam, Kurallar, Çıktı biçimi, Kabul kriterleri). Böylece talimat, kod değişmeden okunup gözden
 * geçirilebilir ve sürüm geçmişinde ayrı izlenir. {@code {{ad}}} biçimindeki yerler çalışırken doldurulur.
 */
public final class PromptLibrary {

    private PromptLibrary() {
    }

    public static String load(String name, Map<String, String> values) {
        String text = read("/prompts/" + name + ".md");
        for (Map.Entry<String, String> value : values.entrySet()) {
            text = text.replace("{{" + value.getKey() + "}}", value.getValue());
        }
        if (text.contains("{{")) {
            throw new IllegalStateException("Talimatta doldurulmamış yer var: " + name);
        }
        return text;
    }

    private static String read(String resource) {
        try (InputStream in = PromptLibrary.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalArgumentException("Talimat dosyası bulunamadı: " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
