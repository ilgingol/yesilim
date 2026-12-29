package com.yesilim.e2e;

import com.yesilim.e2e.pages.LoginPage;
import com.yesilim.e2e.pages.TodayPage;
import com.yesilim.e2e.support.E2ETestBase;
import com.yesilim.e2e.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Hava durumunun sulama planına etkisi. Hava tahmini E2E ortamındaki WireMock'tan gelir:
 * Rize'de her gün yağmur (≥ 5 mm), diğer şehirlerde kuru hava. Böylece sonuç gerçek havaya bağlı değildir.
 */
@DisplayName("Hava durumuna göre sulama")
class WeatherE2ETest extends E2ETestBase {

    @Test
    @DisplayName("Yağmur beklenen şehirde dış mekân bitkisinin sulaması ertelenir, iç mekân bitkisininki ertelenmez")
    void rainPostponesOnlyOutdoorPlants() {
        String email = TestUsers.uniqueEmail("yagmur");
        String token = api.registerAndLogin(email, "Zeynep Kaya");
        api.changeLocation(token, "Rize", 41.02, 40.52);
        api.createPlant(token, "Bahçe domatesi", 2, true, LocalDate.now());
        api.createPlant(token, "Salon sarmaşığı", 2, false, LocalDate.now());

        TodayPage today = LoginPage.open(driver).loginAsUser(email, TestUsers.PASSWORD);

        assertThat(today.weatherChip("Bahçe domatesi")).isEqualTo("Yağmur: ertelendi");
        assertThat(today.weatherChip("Salon sarmaşığı")).isEqualTo("İç mekân");
    }

    @Test
    @DisplayName("Kuru havada dış mekân bitkisinin sulaması ertelenmez")
    void dryWeatherDoesNotPostpone() {
        String email = TestUsers.uniqueEmail("kuru");
        String token = api.registerAndLogin(email, "Can Öztürk");
        api.changeLocation(token, "İzmir", 38.41273, 27.13838);
        api.createPlant(token, "Balkon biberiyesi", 2, true, LocalDate.now());

        TodayPage today = LoginPage.open(driver).loginAsUser(email, TestUsers.PASSWORD);

        assertThat(today.weatherChip("Balkon biberiyesi")).isEqualTo("Dış mekân");
    }
}
