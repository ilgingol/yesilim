package com.yesilim.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.List;
import java.util.Optional;

/** "Bugün" paneli ({@code /}): bugünkü bakım işleri ve bitki kartları. */
public class TodayPage extends BasePage {

    public TodayPage(WebDriver driver) {
        super(driver);
        visible(testId("today-hero"));
    }

    /** Bugün yapılacak işlerin listesindeki bitki adları. Liste boşsa ("Bugün sulama veya gübreleme yok") boş döner. */
    public List<String> taskPlantNames() {
        wait.until(d -> isPresent(testId("today-tasks")) || isPresent(testId("all-done")));
        return all(By.cssSelector("[data-testid='task'] .task-title a")).stream().map(WebElement::getText).toList();
    }

    /** Bitkinin bugünkü işinin açıklaması (ör. "Sulama gecikti, bugün sulayın"). */
    public String taskReason(String plantName) {
        return task(plantName).findElement(By.className("task-reason")).getText();
    }

    /** "Suladım" düğmesine basar ve iş listeden düşene kadar bekler. */
    public TodayPage water(String plantName) {
        task(plantName).findElement(By.cssSelector("[data-testid^='water-']")).click();
        wait.until(d -> !taskPlantNames().contains(plantName));
        return this;
    }

    public boolean allDone() {
        return isPresent(testId("all-done"));
    }

    /** Bitki kartında havanın etkisini gösteren etiket (ör. "Yağmur: ertelendi", "Dış mekân"). */
    public String weatherChip(String plantName) {
        return tile(plantName).findElement(testId("tile-weather")).getText();
    }

    /** Bitki kartında sulamaya kalan süre (ör. "Bugün sulanacak", "Sulama 3 gün sonra"). */
    public String wateringDue(String plantName) {
        return tile(plantName).findElement(By.cssSelector(".plant-tile-due, .plant-tile-body .muted")).getText();
    }

    public PlantDetailPage openPlant(String plantName) {
        tile(plantName).click();
        return new PlantDetailPage(driver);
    }

    private WebElement task(String plantName) {
        taskPlantNames();
        return find(all(testId("task")), ".task-title a", plantName)
                .orElseThrow(() -> new AssertionError("Bugünkü işlerde '" + plantName + "' yok: " + taskPlantNames()));
    }

    private WebElement tile(String plantName) {
        visible(testId("plant-tile"));
        return find(all(testId("plant-tile")), "strong", plantName)
                .orElseThrow(() -> new AssertionError("'" + plantName + "' bitki kartı bulunamadı"));
    }

    private static Optional<WebElement> find(List<WebElement> items, String nameSelector, String name) {
        return items.stream().filter(e -> e.findElement(By.cssSelector(nameSelector)).getText().equals(name)).findFirst();
    }
}
