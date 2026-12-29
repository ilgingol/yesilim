package com.yesilim.agent.config;

import java.nio.file.Path;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Ajanın ayarları. Her ayar ortam değişkeninden okunur; yoksa yerel geliştirme için varsayılan kullanılır.
 * API anahtarı yalnızca ortamdan gelir (CI'da GitHub Secrets), hiçbir dosyaya yazılmaz ve hiçbir çıktıda görünmez.
 *
 * @param appBaseUrl    sınanan uygulamanın adresi
 * @param llmBaseUrl    OpenAI uyumlu sohbet API'sinin kökü (Groq, Ollama …)
 * @param llmModel      kullanılacak model
 * @param llmApiKey     API anahtarı; boşsa ve servis yerel değilse LLM adımları atlanır
 * @param adminEmail    uygulamada ilk yönetici olarak tanımlı e-posta ({@code YESILIM_ADMIN_EMAILS} ile aynı)
 * @param docsPath      uygulamanın belgesi (API tablosu ve kurallar buradan okunur)
 * @param outputDir     raporun yazılacağı klasör
 * @param maxScenarios  LLM'den istenecek en fazla senaryo sayısı
 */
public record AgentConfig(
        String appBaseUrl,
        String llmBaseUrl,
        String llmModel,
        String llmApiKey,
        String adminEmail,
        Path docsPath,
        Path outputDir,
        int maxScenarios,
        Path fixedScenarios,
        boolean requireLlm) {

    public static final String DEFAULT_LLM_BASE_URL = "https://api.groq.com/openai/v1";
    public static final String DEFAULT_LLM_MODEL = "llama-3.3-70b-versatile";
    public static final String DEFAULT_ADMIN_EMAIL = "ai-yonetici@ornek.com";
    public static final String DEFAULT_FIXED_SCENARIOS = "senaryolar/sabit-senaryolar.json";

    public static AgentConfig fromEnvironment() {
        return from(System::getenv);
    }

    public static AgentConfig from(Map<String, String> values) {
        return from(values::get);
    }

    static AgentConfig from(UnaryOperator<String> env) {
        return new AgentConfig(
                trimSlash(value(env, "APP_BASE_URL", "http://localhost:8080")),
                trimSlash(value(env, "LLM_BASE_URL", DEFAULT_LLM_BASE_URL)),
                value(env, "LLM_MODEL", DEFAULT_LLM_MODEL),
                value(env, "LLM_API_KEY", ""),
                value(env, "AGENT_ADMIN_EMAIL", DEFAULT_ADMIN_EMAIL),
                Path.of(value(env, "AGENT_DOCS", "../docs/MIMARI.md")),
                Path.of(value(env, "AGENT_OUTPUT_DIR", "target/ai-agent")),
                Integer.parseInt(value(env, "AGENT_MAX_SCENARIOS", "12")),
                fixedScenarios(env.apply("AGENT_FIXED_SCENARIOS")),
                Boolean.parseBoolean(value(env, "AGENT_REQUIRE_LLM", "false")));
    }

    /** Tanımlı değilse varsayılan dosya; bilerek boş bırakılmışsa sabit senaryo kullanılmaz. */
    private static Path fixedScenarios(String value) {
        if (value == null) {
            return Path.of(DEFAULT_FIXED_SCENARIOS);
        }
        return value.isBlank() ? null : Path.of(value.trim());
    }

    /** LLM'e istek atılabilir mi: anahtar var ya da servis bu bilgisayarda (Ollama anahtar istemez). */
    public boolean llmAvailable() {
        return !llmApiKey.isBlank() || llmBaseUrl.contains("://localhost") || llmBaseUrl.contains("://127.0.0.1");
    }

    /** Anahtarın kendisi asla yazılmaz; yalnızca var olup olmadığı. */
    @Override
    public String toString() {
        return "AgentConfig[app=" + appBaseUrl + ", llm=" + llmBaseUrl + ", model=" + llmModel
                + ", apiKey=" + (llmApiKey.isBlank() ? "yok" : "tanımlı") + ", sabitSenaryolar=" + fixedScenarios
                + ", llmZorunlu=" + requireLlm + "]";
    }

    private static String value(UnaryOperator<String> env, String name, String fallback) {
        String value = env.apply(name);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String trimSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
