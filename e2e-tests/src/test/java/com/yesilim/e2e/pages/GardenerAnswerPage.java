package com.yesilim.e2e.pages;

import org.openqa.selenium.WebDriver;

/** Bahçıvanın bir soruyu yanıtladığı sayfa ({@code /bahcivan/soru/:id}): soru, bitki dosyası ve yanıt formu. */
public class GardenerAnswerPage extends BasePage {

    public GardenerAnswerPage(WebDriver driver) {
        super(driver);
        visible(testId("answer-form"));
    }

    public String questionBody() {
        return text(testId("question-body"));
    }

    /** Bitki dosyası: tür, sulama planı, son bakımlar ve sahibinin şehrinin havası. */
    public String plantFile() {
        return text(testId("plant-file"));
    }

    /** Teşhis ve yanıtı yazar, yeni sulama aralığı önerir ve gönderir; gelen kutusuna dönülür. */
    public GardenerInboxPage answer(String diagnosis, String answer, int suggestedIntervalDays) {
        type(testId("diagnosis"), diagnosis);
        type(testId("answer-text"), answer);
        click(testId("suggest-toggle"));
        type(testId("suggest-days"), String.valueOf(suggestedIntervalDays));
        click(testId("send-answer"));
        waitForPath("/bahcivan");
        return new GardenerInboxPage(driver);
    }
}
