package com.yesilim.e2e.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.events.EventFiringDecorator;

/**
 * Bütün E2E senaryolarının temeli: her test yeni bir Chrome ile başlar ve sonunda tarayıcı kapanır.
 * Tarayıcının her adımı {@link BrowserRecorder} ile kaydedilir ve senaryo bitince {@link RecordingOnFinish} GIF
 * olarak yazar; başarısız olan testin ekran görüntüsü ve sayfası ayrıca {@link ScreenshotOnFailure} ile kaydedilir.
 */
@ExtendWith({RecordingOnFinish.class, ScreenshotOnFailure.class})
public abstract class E2ETestBase {

    protected WebDriver driver;
    protected final ApiClient api = new ApiClient();
    BrowserRecorder recorder;

    @BeforeEach
    void openBrowser() {
        WebDriver chrome = BrowserFactory.chrome();
        if (E2EConfig.RECORD) {
            recorder = new BrowserRecorder(chrome);
            driver = new EventFiringDecorator<>(recorder).decorate(chrome);
        } else {
            driver = chrome;
        }
    }

    @AfterEach
    void closeBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }
}
