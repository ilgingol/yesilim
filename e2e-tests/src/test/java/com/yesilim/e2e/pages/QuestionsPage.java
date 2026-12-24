package com.yesilim.e2e.pages;

import com.yesilim.e2e.support.E2EConfig;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** "Bahçıvana sor" ({@code /sorular}): kullanıcı bitkisi için soru sorar, yanıtı okur ve öneriyi uygular. */
public class QuestionsPage extends BasePage {

    public QuestionsPage(WebDriver driver) {
        super(driver);
        // Sayfa yüklenince ya soru formu ya da "önce bitki ekleyin" ya da "hepsi yanıt bekliyor" görünür.
        wait.until(d -> isPresent(testId("ask-form")) || isPresent(testId("ask-no-plants"))
                || isPresent(testId("ask-all-waiting")));
    }

    public static QuestionsPage open(WebDriver driver) {
        driver.get(E2EConfig.BASE_URL + "/sorular");
        return new QuestionsPage(driver);
    }

    /** Bitkiyi seçip soruyu gönderir. */
    public QuestionsPage ask(String plantName, String question) {
        // Radyo düğmesi görsel olarak gizli; kullanıcı gibi bitkinin kartına tıklanır.
        click(By.xpath("//form[@data-testid='ask-form']//label[.//span[@class='ask-plant-name' and text()='"
                + plantName + "']]"));
        type(testId("ask-body"), question);
        click(testId("ask-submit"));
        wait.until(d -> isPresent(testId("question")));
        return this;
    }

    /** Bitkinin sorusunun durumu: "Yanıt bekliyor", "Yanıtlandı" veya "Öneri uygulandı". */
    public String status(String plantName) {
        return question(plantName).findElement(testId("question-status")).getText();
    }

    /** Bahçıvanın teşhisi ve yanıtı, tek metin olarak. */
    public String answer(String plantName) {
        return question(plantName).findElement(testId("answer")).getText();
    }

    /** Bahçıvanın önerdiği sulama aralığı (ör. "4 günde bir sulayın"). */
    public String suggestion(String plantName) {
        return question(plantName).findElement(By.cssSelector("[data-testid='suggestion'] b")).getText();
    }

    /** "Öneriyi uygula"ya basar ve durum "Öneri uygulandı" olana kadar bekler. */
    public QuestionsPage applySuggestion(String plantName) {
        question(plantName).findElement(testId("apply-suggestion")).click();
        wait.until(d -> status(plantName).equals("Öneri uygulandı"));
        return this;
    }

    public PlantDetailPage openPlant(String plantName) {
        question(plantName).findElement(By.cssSelector(".question-head a")).click();
        return new PlantDetailPage(driver);
    }

    private WebElement question(String plantName) {
        return wait.until(d -> d.findElements(testId("question")).stream()
                .filter(q -> q.findElement(By.cssSelector(".question-head h3")).getText().equals(plantName))
                .findFirst().orElse(null));
    }
}
