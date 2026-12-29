package com.yesilim.e2e;

import com.yesilim.e2e.pages.LoginPage;
import com.yesilim.e2e.pages.PlantFormPage;
import com.yesilim.e2e.pages.RegisterPage;
import com.yesilim.e2e.support.E2ETestBase;
import com.yesilim.e2e.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Hatalı girişlerde kullanıcı anlaşılır bir mesaj görür ve hiçbir şey kaydedilmez. */
@DisplayName("Hatalı form girişleri")
class FormValidationE2ETest extends E2ETestBase {

    @Test
    @DisplayName("Bitki adı boş ve sulama aralığı 0 iken kayıt yapılmaz; iki alanın altında da hata gösterilir")
    void invalidPlantIsRejectedWithFieldErrors() {
        String email = TestUsers.uniqueEmail("form");
        api.registerAndLogin(email, "Elif Şahin");
        LoginPage.open(driver).loginAsUser(email, TestUsers.PASSWORD);

        PlantFormPage form = PlantFormPage.openNew(driver)
                .name("")
                .wateringIntervalDays("0")
                .submit();

        assertThat(form.fieldError("name")).isEqualTo("Bitki adı boş olamaz");
        assertThat(form.fieldError("wateringIntervalDays")).isEqualTo("Sulama aralığı en az 1 gün olmalı");
        assertThat(form.currentPath()).isEqualTo("/bitkiler/yeni");
    }

    @Test
    @DisplayName("Yanlış şifreyle giriş yapılamaz ve hata mesajı gösterilir")
    void wrongPasswordShowsError() {
        String email = TestUsers.uniqueEmail("sifre");
        api.registerAndLogin(email, "Burak Arslan");

        LoginPage login = LoginPage.open(driver).fill(email, "yanlis-sifre-123");
        login.submit();

        assertThat(login.error()).isEqualTo("E-posta veya şifre hatalı");
        assertThat(login.currentPath()).isEqualTo("/giris");
    }

    @Test
    @DisplayName("Kayıtlı bir e-postayla ikinci kez kayıt olunamaz")
    void duplicateEmailIsRejected() {
        String email = TestUsers.uniqueEmail("tekrar");
        api.registerAndLogin(email, "Deniz Aydın");

        RegisterPage register = RegisterPage.open(driver)
                .fillAccount("Başka Biri", email, TestUsers.PASSWORD)
                .submitAccount();

        assertThat(register.accountError()).isEqualTo("Bu e-posta adresi zaten kayıtlı: " + email);
    }
}
