package com.yesilim.e2e.support;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

import java.util.Map;

/**
 * Testlerin kullandığı Chrome. Uygun ChromeDriver'ı Selenium Manager kendisi bulur; elle kurulum gerekmez.
 * Her test kendi tarayıcısıyla başlar: oturum (token) ve sayfa durumu testler arasında taşınmaz.
 */
public final class BrowserFactory {

    private BrowserFactory() {
    }

    public static WebDriver chrome() {
        ChromeOptions options = new ChromeOptions();
        if (E2EConfig.HEADLESS) {
            options.addArguments("--headless=new");
        }
        options.addArguments(
                "--window-size=1366,900",
                "--lang=tr-TR",
                // CI konteynerlerinde paylaşımlı bellek küçüktür; Chrome'un çökmesini önler
                "--no-sandbox",
                "--disable-dev-shm-usage",
                // Arayüz bu ayarda animasyonları kapatır; yarı saydam (henüz görünmeyen) öğe okunmaz
                "--force-prefers-reduced-motion",
                // Test şifreleri için "şifre sızdırıldı" ve "şifreyi kaydet" pencereleri testi engellemesin
                "--disable-features=PasswordLeakDetection,PasswordManagerOnboarding");
        options.setExperimentalOption("prefs", Map.of(
                "intl.accept_languages", "tr-TR,tr",
                "credentials_enable_service", false,
                "profile.password_manager_enabled", false));
        return new ChromeDriver(options);
    }
}
