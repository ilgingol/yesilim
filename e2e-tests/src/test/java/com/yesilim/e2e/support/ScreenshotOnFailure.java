package com.yesilim.e2e.support;

import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Bir senaryo başarısız olursa, tarayıcı kapanmadan hemen önce sayfanın ekran görüntüsünü ve HTML'ini kaydeder:
 * {@code target/e2e-artifacts/<TestSınıfı>/<testMetodu>.png|.html}. CI bu klasörü artifact olarak saklar;
 * hatanın ekranda neye benzediği test çıktısını okumadan görülebilir.
 */
public class ScreenshotOnFailure implements AfterTestExecutionCallback {

    static final Path ARTIFACTS = Path.of("target", "e2e-artifacts");

    @Override
    public void afterTestExecution(ExtensionContext context) {
        if (context.getExecutionException().isEmpty()) {
            return;
        }
        Object instance = context.getRequiredTestInstance();
        if (!(instance instanceof E2ETestBase test) || test.driver == null) {
            return;
        }
        WebDriver driver = test.driver;
        Path folder = ARTIFACTS.resolve(context.getRequiredTestClass().getSimpleName());
        String name = context.getRequiredTestMethod().getName();
        try {
            Files.createDirectories(folder);
            byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            Files.write(folder.resolve(name + ".png"), png);
            Files.writeString(folder.resolve(name + ".html"), driver.getPageSource(), StandardCharsets.UTF_8);
            System.err.println("[E2E] Başarısız senaryonun ekran görüntüsü: " + folder.resolve(name + ".png").toAbsolutePath()
                    + " (adres: " + driver.getCurrentUrl() + ")");
        } catch (IOException | RuntimeException e) {
            System.err.println("[E2E] Ekran görüntüsü alınamadı: " + e.getMessage());
        }
    }
}
