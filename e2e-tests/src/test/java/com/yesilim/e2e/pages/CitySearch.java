package com.yesilim.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/** Şehir arama bileşeni (kayıt ve ayarlar sayfalarında ortak). */
public class CitySearch extends BasePage {

    public CitySearch(WebDriver driver) {
        super(driver);
    }

    public void searchAndChooseFirst(String query) {
        type(By.id("query"), query);
        click(testId("city-search-button"));
        click(By.cssSelector("[data-testid='city-results'] li:first-child button"));
    }
}
