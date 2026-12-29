package com.yesilim.e2e;

import com.yesilim.e2e.pages.GardenerAnswerPage;
import com.yesilim.e2e.pages.GardenerInboxPage;
import com.yesilim.e2e.pages.LoginPage;
import com.yesilim.e2e.pages.PlantDetailPage;
import com.yesilim.e2e.pages.QuestionsPage;
import com.yesilim.e2e.support.E2EConfig;
import com.yesilim.e2e.support.E2ETestBase;
import com.yesilim.e2e.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "Bahçıvana sor": üç rolün birlikte çalıştığı akış. Kullanıcı soru sorar, bahçıvan bitki dosyasına bakıp yanıtlar ve
 * yeni bir sulama aralığı önerir; kullanıcı öneriyi tek tuşla uygular ve bitkisinin planı değişir.
 */
@DisplayName("Bahçıvana sor")
class AskGardenerE2ETest extends E2ETestBase {

    private static final String PLANT = "Salon fikusu";
    private static final String QUESTION = "Alt yaprakları bir haftadır sararıyor, toprağı hep nemli. Ne yapmalıyım?";

    @Test
    @DisplayName("Kullanıcı soru sorar, bahçıvan yanıtlayıp yeni sulama aralığı önerir; "
            + "kullanıcı öneriyi uygulayınca bitkinin planı değişir")
    void userAsksGardenerAnswersAndUserAppliesSuggestion() {
        String userEmail = TestUsers.uniqueEmail("soru");
        String userToken = api.registerAndLogin(userEmail, "Gül Yıldız");
        api.changeLocation(userToken, "İzmir", 38.41273, 27.13838);
        api.createPlant(userToken, PLANT, 7, false, LocalDate.now());

        String gardenerEmail = TestUsers.uniqueEmail("bahcivan");
        String gardenerToken = api.registerAndLogin(gardenerEmail, "Hasan Usta");
        api.changeRole(api.ensureAccount(E2EConfig.ADMIN_EMAIL, "E2E Yönetici"), gardenerToken, "GARDENER");

        // 1. Kullanıcı soruyu sorar
        LoginPage.open(driver).loginAsUser(userEmail, TestUsers.PASSWORD);
        QuestionsPage questions = QuestionsPage.open(driver).ask(PLANT, QUESTION);
        assertThat(questions.lastToast()).isEqualTo("Sorunuz bahçıvana iletildi");
        assertThat(questions.status(PLANT)).isEqualTo("Yanıt bekliyor");
        long questionId = api.latestQuestionId(userToken);
        LoginPage login = questions.nav().logout();

        // 2. Bahçıvan gelen kutusunda soruyu görür; soranın adı ve şehri görünür, e-postası görünmez
        login.chooseRole(LoginPage.Role.GARDENER).fill(gardenerEmail, TestUsers.PASSWORD).submit();
        GardenerInboxPage inbox = new GardenerInboxPage(driver);
        assertThat(inbox.row(questionId)).contains(PLANT, QUESTION, "Gül Yıldız", "İzmir").doesNotContain(userEmail);

        GardenerAnswerPage answerPage = inbox.open(questionId);
        assertThat(answerPage.questionBody()).isEqualTo(QUESTION);
        assertThat(answerPage.plantFile()).contains("7 günde bir");
        inbox = answerPage.answer("Fazla sulama",
                "Toprak kurumadan sulanıyor; kökler havasız kalıyor. Sulamadan önce üst 2–3 cm'nin kuruduğunu kontrol edin.", 10);
        assertThat(inbox.lastToast()).isEqualTo("Yanıtınız kullanıcıya iletildi");
        assertThat(inbox.isWaiting(questionId)).isFalse();
        login = inbox.nav().logout();

        // 3. Kullanıcı yanıtı görür ve öneriyi uygular
        login.loginAsUser(userEmail, TestUsers.PASSWORD);
        assertThat(login.nav().unreadAnswers()).isEqualTo(1);
        questions = QuestionsPage.open(driver);
        assertThat(questions.status(PLANT)).isEqualTo("Yanıtlandı");
        assertThat(questions.answer(PLANT)).contains("Hasan Usta", "Fazla sulama", "üst 2–3 cm");
        assertThat(questions.suggestion(PLANT)).isEqualTo("10 günde bir sulayın");

        questions.applySuggestion(PLANT);
        assertThat(questions.lastToast()).isEqualTo(PLANT + " artık 10 günde bir sulanacak");

        PlantDetailPage detail = questions.openPlant(PLANT);
        assertThat(detail.wateringSchedule()).startsWith("Her 10 günde bir");
    }
}
