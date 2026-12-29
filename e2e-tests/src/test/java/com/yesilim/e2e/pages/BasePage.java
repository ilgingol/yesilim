package com.yesilim.e2e.pages;

import com.yesilim.e2e.support.E2EConfig;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.util.List;

/**
 * Page Object'lerin ortak temeli. Öğeler arayüzdeki {@code data-testid} etiketleriyle bulunur: metin, renk veya
 * sayfa düzeni değişse de testler kırılmaz. Her işlem öğenin hazır olmasını bekler; sabit {@code sleep} kullanılmaz.
 */
public abstract class BasePage {

    protected final WebDriver driver;
    protected final WebDriverWait wait;

    protected BasePage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, E2EConfig.TIMEOUT);
    }

    protected static By testId(String id) {
        return By.cssSelector("[data-testid='" + id + "']");
    }

    protected void open(String path) {
        driver.get(E2EConfig.BASE_URL + path);
    }

    protected WebElement visible(By locator) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    protected void click(By locator) {
        wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
    }

    /** Alanı temizleyip yazar. React kontrollü alanlarda {@code clear()} değişikliği bildirmediği için tümünü seçip siler. */
    protected void type(By locator, String text) {
        WebElement field = visible(locator);
        field.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.DELETE);
        field.sendKeys(text);
    }

    /**
     * Tarih alanına değer verir. Tarayıcının tarih seçicisi klavyeden dile göre farklı biçim beklediği için değer
     * doğrudan atanır ve React'e "input" olayıyla bildirilir (kullanıcının seçmesiyle aynı sonuç).
     */
    protected void setDate(By locator, String isoDate) {
        WebElement field = visible(locator);
        ((JavascriptExecutor) driver).executeScript("""
                const [field, value] = arguments;
                Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(field, value);
                field.dispatchEvent(new Event('input', { bubbles: true }));
                """, field, isoDate);
    }

    protected String text(By locator) {
        return visible(locator).getText();
    }

    protected boolean isPresent(By locator) {
        return !driver.findElements(locator).isEmpty();
    }

    protected List<WebElement> all(By locator) {
        return driver.findElements(locator);
    }

    /**
     * Eşleşen öğelerin yazıları; hepsi ekranda görünür olana kadar bekler. Selenium görünmeyen öğenin yazısını boş
     * döndürür, liste yeniden çizilirken okunursa boş ya da eski bir değer sınanmış olurdu.
     */
    protected List<String> visibleTexts(By locator) {
        return wait.until(d -> {
            try {
                List<String> texts = d.findElements(locator).stream().map(WebElement::getText).toList();
                return texts.stream().anyMatch(String::isBlank) ? null : texts;
            } catch (StaleElementReferenceException e) {
                return null;
            }
        });
    }

    /** Adres verilen yola ({@code /bahcivan} gibi) gelene kadar bekler; yönlendirmeleri sınamak için. */
    public void waitForPath(String path) {
        wait.until(d -> currentPath().equals(path));
    }

    /** Üst çubuk (oturumdaki kullanıcı, menü, çıkış). */
    public NavBar nav() {
        return new NavBar(driver);
    }

    public String currentPath() {
        String url = driver.getCurrentUrl();
        return url == null ? "" : url.substring(E2EConfig.BASE_URL.length()).replaceAll("[?#].*$", "");
    }

    /** Son gösterilen bildirimin (toast) metni. */
    public String lastToast() {
        List<WebElement> toasts = wait.until(ExpectedConditions.visibilityOfAllElementsLocatedBy(testId("toast")));
        return toasts.get(toasts.size() - 1).getText();
    }
}
