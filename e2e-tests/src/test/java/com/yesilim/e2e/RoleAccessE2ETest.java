package com.yesilim.e2e;

import com.yesilim.e2e.pages.AdminUsersPage;
import com.yesilim.e2e.pages.ForbiddenPage;
import com.yesilim.e2e.pages.LoginPage;
import com.yesilim.e2e.support.E2EConfig;
import com.yesilim.e2e.support.E2ETestBase;
import com.yesilim.e2e.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Oturum ve rol ayrımı: her rol yalnızca kendi panelini kullanır. */
@DisplayName("Oturum ve rol yetkileri")
class RoleAccessE2ETest extends E2ETestBase {

    @Test
    @DisplayName("Giriş yapmamış ziyaretçi korunan bir sayfayı açmak isterse giriş sayfasına yönlendirilir; "
            + "yönetici seçeneği gösterilmez")
    void anonymousVisitorIsSentToLogin() {
        driver.get(E2EConfig.BASE_URL + "/bitkiler");

        LoginPage login = new LoginPage(driver);
        assertThat(login.currentPath()).isEqualTo("/giris");
        assertThat(login.roleTabs()).containsExactly("Kullanıcı", "Bahçıvan");
    }

    @Test
    @DisplayName("Kullanıcı yönetim paneline giremez")
    void userCannotOpenAdminPanel() {
        String email = TestUsers.uniqueEmail("yetki");
        api.registerAndLogin(email, "Selin Koç");
        LoginPage.open(driver).loginAsUser(email, TestUsers.PASSWORD);

        driver.get(E2EConfig.BASE_URL + "/yonetim");

        assertThat(new ForbiddenPage(driver).message()).isEqualTo("Bu sayfa yöneticiler içindir");
    }

    @Test
    @DisplayName("Yönetici bir kullanıcıyı bahçıvan yapar; o kullanıcı bir sonraki girişinde bahçıvan paneline yönlendirilir")
    void adminPromotesUserToGardener() {
        String email = TestUsers.uniqueEmail("bahcivan");
        api.registerAndLogin(email, "Okan Çelik");
        api.ensureAccount(E2EConfig.ADMIN_EMAIL, "E2E Yönetici");

        // Yönetici sekmesi yok: yönetici sekme seçmeden girer ve doğrudan kendi paneline alınır.
        LoginPage admin = LoginPage.open(driver).fill(E2EConfig.ADMIN_EMAIL, TestUsers.PASSWORD);
        admin.submit();
        admin.waitForPath("/yonetim");
        AdminUsersPage users = AdminUsersPage.fromPanelMenu(driver).changeRole(email, "Bahçıvan");
        assertThat(users.lastToast()).isEqualTo("Okan Çelik artık bahçıvan");

        LoginPage login = users.nav().logout();
        login.chooseRole(LoginPage.Role.GARDENER).fill(email, TestUsers.PASSWORD).submit();
        login.waitForPath("/bahcivan");
        assertThat(login.currentPath()).isEqualTo("/bahcivan");
    }
}
