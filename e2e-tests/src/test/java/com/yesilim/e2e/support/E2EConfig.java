package com.yesilim.e2e.support;

import java.time.Duration;

/**
 * E2E testlerinin ayarları. Her ayar önce {@code -D} sistem özelliğinden, sonra ortam değişkeninden okunur;
 * ikisi de yoksa yerel geliştirme için varsayılan kullanılır.
 */
public final class E2EConfig {

    /** Test edilen uygulamanın adresi. */
    public static final String BASE_URL = trimTrailingSlash(setting("e2e.baseUrl", "E2E_BASE_URL", "http://localhost:8080"));

    /** {@code true}: tarayıcı penceresiz çalışır (CI). Yerelde izlemek için {@code -De2e.headless=false}. */
    public static final boolean HEADLESS = Boolean.parseBoolean(setting("e2e.headless", "E2E_HEADLESS", "true"));

    /**
     * {@code true}: her senaryonun tarayıcı ekranı adım adım kaydedilir ve {@code target/e2e-kayitlar} altına GIF
     * olarak yazılır. Kapatmak için {@code -De2e.kayit=false}.
     */
    public static final boolean RECORD = Boolean.parseBoolean(setting("e2e.kayit", "E2E_KAYIT", "true"));

    /**
     * Uygulamada ilk yönetici olarak tanımlı e-posta (uygulamanın {@code YESILIM_ADMIN_EMAILS} ayarıyla aynı olmalı).
     * Bu adresle kayıt olan hesap yönetici olur.
     */
    public static final String ADMIN_EMAIL = setting("e2e.adminEmail", "E2E_ADMIN_EMAIL", "e2e-yonetici@ornek.com");

    /** Bir öğenin görünmesi veya bir koşulun gerçekleşmesi için en fazla beklenen süre. */
    public static final Duration TIMEOUT = Duration.ofSeconds(10);

    private E2EConfig() {
    }

    private static String setting(String property, String environment, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(environment);
        }
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
