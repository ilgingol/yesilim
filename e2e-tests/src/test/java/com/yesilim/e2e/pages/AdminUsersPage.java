package com.yesilim.e2e.pages;

import com.yesilim.e2e.support.E2EConfig;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

/** Yönetim panelindeki kullanıcı listesi ({@code /yonetim/kullanicilar}): hesaplar ve rolleri. */
public class AdminUsersPage extends BasePage {

    public AdminUsersPage(WebDriver driver) {
        super(driver);
        visible(testId("admin-users"));
    }

    public static AdminUsersPage open(WebDriver driver) {
        driver.get(E2EConfig.BASE_URL + "/yonetim/kullanicilar");
        return new AdminUsersPage(driver);
    }

    /** Yönetim panelinin menüsünden "Kullanıcılar" sekmesine geçer (yönetici girişte "Genel bakış"a düşer). */
    public static AdminUsersPage fromPanelMenu(WebDriver driver) {
        new AdminUsersPage.Menu(driver).openUsers();
        return new AdminUsersPage(driver);
    }

    /** Yönetim panelinin yan menüsü. */
    private static final class Menu extends BasePage {
        Menu(WebDriver driver) {
            super(driver);
        }

        void openUsers() {
            click(testId("panel-users"));
        }
    }

    /** Kullanıcıyı e-postasıyla arar ve rolünü değiştirir (ör. "Bahçıvan"). */
    public AdminUsersPage changeRole(String email, String roleLabel) {
        type(testId("user-search"), email);
        WebElement row = wait.until(d -> d.findElements(testId("user-row")).stream()
                .filter(r -> r.getText().contains(email)).findFirst().orElse(null));
        new Select(row.findElement(By.cssSelector("select[data-testid^='role-select-']"))).selectByVisibleText(roleLabel);
        return this;
    }
}
