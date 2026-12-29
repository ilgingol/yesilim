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

    /** "Sorular" menüsündeki okunmamış yanıt sayısı; yoksa 0. */
    public int unreadAnswers() {
        visible(testId("current-user"));
        return all(testId("unread-count")).stream().findFirst()
                .map(e -> Integer.parseInt(e.getText().replaceAll("\\D", ""))).orElse(0);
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
