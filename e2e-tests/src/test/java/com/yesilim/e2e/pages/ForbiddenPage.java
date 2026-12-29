package com.yesilim.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Hesabın rolüne kapalı bir panel açıldığında gösterilen "yetkiniz yok" ekranı. */
public class ForbiddenPage extends BasePage {

    public ForbiddenPage(WebDriver driver) {
        super(driver);
        visible(testId("panel-forbidden"));
    }

    public String message() {
        return text(By.cssSelector("[data-testid='panel-forbidden'] h1"));
    }
}
