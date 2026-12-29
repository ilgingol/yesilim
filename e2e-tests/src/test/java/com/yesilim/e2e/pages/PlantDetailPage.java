package com.yesilim.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.List;

/** Bitki ayrıntısı ({@code /bitkiler/:id}): bilgiler, "Suladım" düğmesi ve bakım geçmişi. */
public class PlantDetailPage extends BasePage {

    public PlantDetailPage(WebDriver driver) {
        super(driver);
        visible(testId("plant-title"));
    }

    public String title() {
        return text(testId("plant-title"));
    }

    /** Bitkinin kimliği, adresten ({@code /bitkiler/42}) okunur. */
    public long plantId() {
        return Long.parseLong(currentPath().replaceAll(".*/bitkiler/(\\d+).*", "$1"));
    }

    /** Bakım geçmişindeki kayıtlar, en yeniden eskiye (ör. "Sulandı · 24 Aralık 2026 Perşembe · Bugün"). */
    public List<String> history() {
        wait.until(d -> isPresent(testId("history")) || isPresent(testId("history-empty")));
        return all(By.cssSelector("[data-testid='history'] li")).stream()
                .map(WebElement::getText).map(t -> t.replace('\n', ' ')).toList();
    }

    /** Sulama kartındaki aralık ve son sulama (ör. "Her 4 günde bir · son: 24 Ara"). */
    public String wateringSchedule() {
        return text(By.xpath("//section[.//h2[text()='Sulama']]//p[starts-with(normalize-space(), 'Her ')]"));
    }

    /** "Suladım" der ve kayıt geçmişe düşene kadar bekler. */
    public PlantDetailPage water() {
        int before = history().size();
        click(testId("water-" + plantId()));
        wait.until(d -> history().size() > before);
        return this;
    }
}
