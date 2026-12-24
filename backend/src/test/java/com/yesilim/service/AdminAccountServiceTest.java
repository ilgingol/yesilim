package com.yesilim.service;

import com.yesilim.model.AppUser;
import com.yesilim.model.Role;
import com.yesilim.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminAccountServiceTest {

    private final UserRepository repository = mock(UserRepository.class);

    @Test
    void emptyConfigurationHasNoAdmins() {
        AdminAccountService accounts = new AdminAccountService("", repository);

        assertThat(accounts.isConfiguredAdmin("ayse@ornek.com")).isFalse();
        accounts.run(null);
        verifyNoInteractions(repository);
    }

    @Test
    void existingAccountIsPromotedOnStartup() {
        AppUser user = new AppUser("yonetici@ornek.com", "hash", "Yönetici", Instant.EPOCH);
        when(repository.findByEmail("yonetici@ornek.com")).thenReturn(Optional.of(user));
        when(repository.findByEmail("yok@ornek.com")).thenReturn(Optional.empty());

        new AdminAccountService("Yonetici@Ornek.com,yok@ornek.com", repository).run(null);

        assertThat(user.getRole()).isEqualTo(Role.ADMIN);
        verify(repository).findByEmail("yok@ornek.com");
    }

    @Test
    void turkishLocaleDoesNotBreakEmailMatching() {
        java.util.Locale original = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"));
            AdminAccountService accounts = new AdminAccountService("IRMAK@ornek.com", repository);
            assertThat(accounts.isConfiguredAdmin("irmak@ornek.com")).isTrue();
        } finally {
            java.util.Locale.setDefault(original);
        }
    }
}
