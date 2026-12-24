package com.yesilim.e2e.pages;

import org.openqa.selenium.WebDriver;

/** Bütün panellerde görünen üst çubuk: menü, oturumdaki kullanıcı ve çıkış. */
public class NavBar extends BasePage {

    public NavBar(WebDriver driver) {
        super(driver);
    }

    public String currentUser() {
        return text(testId("current-user"));
    }

    /** Menüden "Bugün" paneline geçer. */
    public TodayPage goToday() {
        click(testId("nav-today"));
        return new TodayPage(driver);
    }

    public LoginPage logout() {
        click(testId("logout"));
        return new LoginPage(driver);
    }
}
