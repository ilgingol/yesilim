package com.yesilim.e2e.pages;

import com.yesilim.e2e.support.E2EConfig;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Üç adımlı kayıt ({@code /kayit}): hesap bilgileri, konum, ilk bitki. */
public class RegisterPage extends BasePage {

    public RegisterPage(WebDriver driver) {
        super(driver);
    }

    public static RegisterPage open(WebDriver driver) {
        driver.get(E2EConfig.BASE_URL + "/kayit");
        RegisterPage page = new RegisterPage(driver);
        page.visible(testId("register-form"));
        return page;
    }

    // --- 1. adım: hesap ---

    public RegisterPage fillAccount(String displayName, String email, String password) {
        type(By.id("displayName"), displayName);
        type(By.id("email"), email);
        type(By.id("password"), password);
        return this;
    }

    /** Hesabı oluşturur; başarılıysa konum adımı açılır. */
    public RegisterPage submitAccount() {
        click(testId("register-submit"));
        return this;
    }

    public String accountError() {
        return text(testId("register-error"));
    }

    // --- 2. adım: konum ---

    public RegisterPage waitForLocationStep() {
        visible(testId("location-step"));
        return this;
    }

    /** Şehri arar ve ilk sonucu seçer. */
    public RegisterPage chooseCity(String query) {
        new CitySearch(driver).searchAndChooseFirst(query);
        wait.until(d -> text(testId("register-city")).contains(query));
        return this;
    }

    public String chosenCity() {
        return text(testId("register-city"));
    }

    public RegisterPage continueFromLocation() {
        click(testId("location-next"));
        visible(testId("first-plant-step"));
        return this;
    }

    // --- 3. adım: ilk bitki ---

    /** Katalogda türü arar ve seçer (ör. "Fesleğen" → {@code species-feslegen}). */
    public RegisterPage chooseSpecies(String search, String slug) {
        type(testId("species-search"), search);
        click(testId("species-" + slug));
        visible(testId("species-selected"));
        return this;
    }

    public RegisterPage namePlant(String name) {
        type(By.id("plantName"), name);
        return this;
    }

    /** İlk bitkiyi kaydeder; kayıt tamamlanır ve "Bugün" sayfası açılır. */
    public TodayPage saveFirstPlant() {
        click(testId("first-plant-save"));
        return new TodayPage(driver);
    }
}
