package com.yesilim.e2e.pages;

import com.yesilim.e2e.support.E2EConfig;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

import java.time.LocalDate;

/** Bitki ekleme / düzenleme formu ({@code /bitkiler/yeni}, {@code /bitkiler/:id/duzenle}). */
public class PlantFormPage extends BasePage {

    public PlantFormPage(WebDriver driver) {
        super(driver);
        visible(testId("plant-form"));
    }

    public static PlantFormPage openNew(WebDriver driver) {
        driver.get(E2EConfig.BASE_URL + "/bitkiler/yeni");
        return new PlantFormPage(driver);
    }

    public PlantFormPage name(String name) {
        type(By.id("name"), name);
        return this;
    }

    public PlantFormPage wateringIntervalDays(String days) {
        type(By.id("wateringIntervalDays"), days);
        return this;
    }

    public PlantFormPage lastWatered(LocalDate date) {
        setDate(By.id("lastWatered"), date.toString());
        return this;
    }

    public PlantFormPage outdoor() {
        click(testId("outdoor"));
        return this;
    }

    /** Kaydeder; başarılıysa bitkinin ayrıntı sayfası açılır. */
    public PlantDetailPage save() {
        submit();
        return new PlantDetailPage(driver);
    }

    /** Kaydet'e basar ama sayfa değiştirmez (doğrulama hatası beklenen durumlar için). */
    public PlantFormPage submit() {
        click(testId("save-plant"));
        return this;
    }

    /** Alanın altındaki doğrulama mesajı ({@code error-<alan>}). */
    public String fieldError(String field) {
        return text(testId("error-" + field));
    }
}
