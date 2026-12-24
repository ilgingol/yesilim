package com.yesilim.e2e.pages;

import com.yesilim.e2e.support.E2EConfig;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

import java.util.Locale;

/** Giriş sayfası ({@code /giris}): rol sekmesi, e-posta, şifre. */
public class LoginPage extends BasePage {

    /** Giriş sayfasındaki rol sekmeleri. */
    public enum Role { USER, GARDENER, ADMIN }

    public LoginPage(WebDriver driver) {
        super(driver);
        visible(testId("login-form"));
    }

    public static LoginPage open(WebDriver driver) {
        driver.get(E2EConfig.BASE_URL + "/giris");
        return new LoginPage(driver);
    }

    public LoginPage chooseRole(Role role) {
        // Radyo düğmesi görsel olarak gizli; kullanıcı gibi etiketine tıklanır.
        // Locale.ROOT: Türkçe sistemde "ADMIN".toLowerCase() "admın" olur.
        String id = "login-role-" + role.name().toLowerCase(Locale.ROOT);
        click(By.xpath("//input[@data-testid='" + id + "']/parent::label"));
        return this;
    }

    public LoginPage fill(String email, String password) {
        type(By.id("email"), email);
        type(By.id("password"), password);
        return this;
    }

    /** Kullanıcı olarak giriş yapar ve "Bugün" sayfasını döndürür. */
    public TodayPage loginAsUser(String email, String password) {
        fill(email, password).submit();
        return new TodayPage(driver);
    }

    public void submit() {
        click(testId("login-submit"));
    }

    /** Hatalı girişten sonra gösterilen mesaj. */
    public String error() {
        return text(testId("login-error"));
    }
}
