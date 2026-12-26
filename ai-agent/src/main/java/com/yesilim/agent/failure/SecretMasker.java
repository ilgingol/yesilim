package com.yesilim.agent.failure;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Günlük ve hata mesajlarındaki gizli değerleri LLM'e ve rapora gitmeden önce {@code ***} ile değiştirir.
 * İki katman: ortam değişkenlerindeki gerçek gizli değerler (nerede geçerse geçsin) ve bilinen biçimler (şifre/anahtar
 * atamaları, Bearer belirteci, JWT, sağlayıcı anahtarları, adresteki kullanıcı şifresi).
 */
public final class SecretMasker {

    public static final String MASK = "***";

    /** Değerleri maskelenecek ortam değişkenleri (uygulamanın ve CI'ın gizli ayarları). */
    static final List<String> SECRET_VARIABLES = List.of(
            "LLM_API_KEY", "OPENWEATHERMAP_API_KEY", "DB_PASSWORD", "JWT_SECRET", "GITHUB_TOKEN", "GH_TOKEN");

    private static final int MIN_LITERAL_LENGTH = 6;

    private static final List<Rule> RULES = List.of(
            new Rule(Pattern.compile("(?i)\\b(password|passwd|pwd|secret|token|api[_-]?key|apikey|appid|access[_-]?key"
                    + "|client[_-]?secret)([\"']?\\s*[=:]\\s*[\"']?)([^\\s\"'&,;)]{4,})"), m -> m.group(1) + m.group(2) + MASK),
            new Rule(Pattern.compile("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{8,}"), m -> "Bearer " + MASK),
            new Rule(Pattern.compile("\\beyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}"), m -> MASK),
            new Rule(Pattern.compile("\\b(?:gsk|ghp|gho|ghs|ghu|github_pat)_[A-Za-z0-9_]{16,}|\\bsk-[A-Za-z0-9_-]{16,}"),
                    m -> MASK),
            new Rule(Pattern.compile("(://[^/\\s:@]+:)(?!\\*\\*\\*@)[^@\\s/]+@"), m -> m.group(1) + MASK + "@"));

    private final List<String> literals;
    private int count;

    public SecretMasker(Collection<String> secretValues) {
        this.literals = secretValues.stream().filter(Objects::nonNull).map(String::trim)
                .filter(v -> v.length() >= MIN_LITERAL_LENGTH).distinct()
                .sorted(Comparator.comparingInt(String::length).reversed()).toList();
    }

    public static SecretMasker fromEnvironment(Map<String, String> env) {
        List<String> values = new ArrayList<>();
        SECRET_VARIABLES.forEach(name -> values.add(env.get(name)));
        return new SecretMasker(values);
    }

    public String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        String result = text;
        for (String literal : literals) {
            int found = countOf(result, literal);
            if (found > 0) {
                count += found;
                result = result.replace(literal, MASK);
            }
        }
        for (Rule rule : RULES) {
            Matcher matcher = rule.pattern().matcher(result);
            StringBuilder out = new StringBuilder();
            while (matcher.find()) {
                count++;
                matcher.appendReplacement(out, Matcher.quoteReplacement(rule.replacement().apply(matcher)));
            }
            matcher.appendTail(out);
            result = out.toString();
        }
        return result;
    }

    /** Şimdiye kadar maskelenen değer sayısı (raporda gösterilir). */
    public int count() {
        return count;
    }

    private static int countOf(String text, String part) {
        int n = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
            n++;
        }
        return n;
    }

    private record Rule(Pattern pattern, Function<Matcher, String> replacement) {
    }
}
