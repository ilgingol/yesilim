package com.yesilim.e2e;

import com.yesilim.e2e.pages.LoginPage;
import com.yesilim.e2e.pages.PlantDetailPage;
import com.yesilim.e2e.pages.PlantFormPage;
import com.yesilim.e2e.pages.RegisterPage;
import com.yesilim.e2e.pages.TodayPage;
import com.yesilim.e2e.support.E2ETestBase;
import com.yesilim.e2e.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Uygulamanın ana iş akışı: kayıt olan kullanıcı bitkisini ekler, sulama zamanını görür ve suladığını kaydeder. */
@DisplayName("Kullanıcı yolculuğu")
class UserJourneyE2ETest extends E2ETestBase {

    @Test
    @DisplayName("Yeni kullanıcı kayıt olur, şehrini ve ilk bitkisini seçer; çıkıp tekrar girdiğinde bitkisi yerindedir")
    void newUserRegistersWithCityAndFirstPlant() {
        String email = TestUsers.uniqueEmail("kayit");

        TodayPage today = RegisterPage.open(driver)
                .fillAccount("Ayşe Yılmaz", email, TestUsers.PASSWORD)
                .submitAccount()
                .waitForLocationStep()
                .chooseCity("İzmir")
                .continueFromLocation()
                .chooseSpecies("Fesleğen", "feslegen")
                .namePlant("Mutfak fesleğeni")
                .saveFirstPlant();

        assertThat(today.nav().currentUser()).isEqualTo("Ayşe Yılmaz");
        assertThat(today.wateringDue("Mutfak fesleğeni")).isNotBlank();

        LoginPage login = today.nav().logout();
        TodayPage again = login.loginAsUser(email, TestUsers.PASSWORD);
        assertThat(again.weatherChip("Mutfak fesleğeni")).isEqualTo("İç mekân");
    }

    @Test
    @DisplayName("Sulaması geciken bitki 'Bugün' panelinde görünür; 'Suladım' denince listeden düşer ve bakım geçmişine yazılır")
    void overduePlantAppearsTodayAndWateringIsRecorded() {
        String email = TestUsers.uniqueEmail("sulama");
        String token = api.registerAndLogin(email, "Mehmet Demir");
        api.changeLocation(token, "İzmir", 38.41273, 27.13838);

        TodayPage today = LoginPage.open(driver).loginAsUser(email, TestUsers.PASSWORD);
        PlantDetailPage detail = PlantFormPage.openNew(driver)
                .name("Salon kauçuğu")
                .wateringIntervalDays("3")
                .lastWatered(LocalDate.now().minusDays(10))
                .save();
        assertThat(detail.title()).isEqualTo("Salon kauçuğu");
        assertThat(detail.history()).isEmpty();

        today = detail.nav().goToday();
        assertThat(today.taskPlantNames()).containsExactly("Salon kauçuğu");
        assertThat(today.taskReason("Salon kauçuğu")).isEqualTo("Sulama gecikti, bugün sulayın");

        today.water("Salon kauçuğu");
        assertThat(today.allDone()).isTrue();

        detail = today.openPlant("Salon kauçuğu");
        assertThat(detail.history()).singleElement().asString().startsWith("Sulandı").contains("Bugün");
    }
}
