package com.yesilim.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Bahçıvan panelinin gelen kutusu ({@code /bahcivan}): yanıt bekleyen ve yanıtlanmış sorular. */
public class GardenerInboxPage extends BasePage {

    public GardenerInboxPage(WebDriver driver) {
        super(driver);
        visible(testId("tab-open"));
    }

    /** Sorunun gelen kutusundaki satırı (bitki, soru, soran kişi ve şehri), tek metin olarak. */
    public String row(long questionId) {
        return waitingRow(questionId).getText();
    }

    /** Yanıt bekleyen sorular arasında bu soru var mı? */
    public boolean isWaiting(long questionId) {
        click(testId("tab-open"));
        wait.until(d -> isPresent(testId("inbox")) || isPresent(testId("inbox-empty")));
        return isPresent(link(questionId));
    }

    public GardenerAnswerPage open(long questionId) {
        waitingRow(questionId).click();
        return new GardenerAnswerPage(driver);
    }

    private WebElement waitingRow(long questionId) {
        click(testId("tab-open"));
        return visible(link(questionId));
    }

    private static By link(long questionId) {
        return By.cssSelector("[data-testid='inbox-row'][href$='/bahcivan/soru/" + questionId + "']");
    }
}
