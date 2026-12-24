package com.yesilim.e2e.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.WebDriver;

/**
 * Bütün E2E senaryolarının temeli: her test yeni bir Chrome ile başlar ve sonunda tarayıcı kapanır.
 * Başarısız olan testin ekran görüntüsü {@link ScreenshotOnFailure} ile kaydedilir.
 */
@ExtendWith(ScreenshotOnFailure.class)
public abstract class E2ETestBase {

    protected WebDriver driver;
    protected final ApiClient api = new ApiClient();

    @BeforeEach
    void openBrowser() {
        driver = BrowserFactory.chrome();
    }

    @AfterEach
    void closeBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }
}
