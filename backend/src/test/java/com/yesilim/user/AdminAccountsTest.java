package com.yesilim.user;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminAccountsTest {

    private final UserRepository repository = mock(UserRepository.class);

    @Test
    void emptyConfigurationHasNoAdmins() {
        AdminAccounts accounts = new AdminAccounts("", repository);

        assertThat(accounts.isConfiguredAdmin("ayse@ornek.com")).isFalse();
        accounts.run(null);
        verifyNoInteractions(repository);
    }

    @Test
    void existingAccountIsPromotedOnStartup() {
        AppUser user = new AppUser("yonetici@ornek.com", "hash", "Yönetici", Instant.EPOCH);
        when(repository.findByEmail("yonetici@ornek.com")).thenReturn(Optional.of(user));
        when(repository.findByEmail("yok@ornek.com")).thenReturn(Optional.empty());

        new AdminAccounts("Yonetici@Ornek.com,yok@ornek.com", repository).run(null);

        assertThat(user.getRole()).isEqualTo(Role.ADMIN);
        verify(repository).findByEmail("yok@ornek.com");
    }

    @Test
    void turkishLocaleDoesNotBreakEmailMatching() {
        java.util.Locale original = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"));
            AdminAccounts accounts = new AdminAccounts("IRMAK@ornek.com", repository);
            assertThat(accounts.isConfiguredAdmin("irmak@ornek.com")).isTrue();
        } finally {
            java.util.Locale.setDefault(original);
        }
    }
}
