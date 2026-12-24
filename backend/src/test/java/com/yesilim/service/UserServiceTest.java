package com.yesilim.service;

import com.yesilim.dto.request.RegisterRequest;
import com.yesilim.exception.EmailAlreadyUsedException;
import com.yesilim.model.AppUser;
import com.yesilim.model.Location;
import com.yesilim.model.Role;
import com.yesilim.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final Instant NOW = Instant.parse("2026-06-10T09:00:00Z");

    @Mock
    private UserRepository repository;

    /** Testleri hızlandırmak için düşük maliyetli (4) BCrypt; üretimde varsayılan maliyet (10) kullanılır. */
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserService service;
    private Locale originalLocale;

    @BeforeEach
    void setUp() {
        service = new UserService(repository, encoder, Clock.fixed(NOW, ZoneOffset.UTC),
                new AdminAccountService(" Yonetici@Ornek.com , ", repository));
        originalLocale = Locale.getDefault();
    }

    @AfterEach
    void restoreLocale() {
        Locale.setDefault(originalLocale);
    }

    @Test
    void registerNormalizesEmailAndHashesPassword() {
        when(repository.existsByEmail("ayse@ornek.com")).thenReturn(false);
        when(repository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        AppUser user = service.register(new RegisterRequest("  Ayse@Ornek.COM ", "gizli-sifre-1", " Ayşe Yılmaz "));

        assertThat(user.getEmail()).isEqualTo("ayse@ornek.com");
        assertThat(user.getDisplayName()).isEqualTo("Ayşe Yılmaz");
        assertThat(user.getCreatedAt()).isEqualTo(NOW);
        assertThat(user.getPasswordHash())
                .isNotEqualTo("gizli-sifre-1")
                .startsWith("$2");
        assertThat(encoder.matches("gizli-sifre-1", user.getPasswordHash())).isTrue();
        assertThat(user.getLocation()).isEqualTo(Location.DEFAULT);
        assertThat(user.isLocationChosen()).isFalse();
    }

    @Test
    void changeLocationUpdatesUser() {
        AppUser user = new AppUser("ayse@ornek.com", "hash", "Ayşe", NOW);
        when(repository.findById(7L)).thenReturn(Optional.of(user));
        Location izmir = new Location("İzmir", 38.42, 27.14);

        AppUser changed = service.changeLocation(7L, izmir);

        assertThat(changed.getLocation()).isEqualTo(izmir);
        assertThat(changed.isLocationChosen()).isTrue();
    }

    @Test
    void changeDisplayNameTrimsTheName() {
        AppUser user = new AppUser("ayse@ornek.com", "hash", "Ayşe", NOW);
        when(repository.findById(7L)).thenReturn(Optional.of(user));

        assertThat(service.changeDisplayName(7L, "  Ayşe Yılmaz ").getDisplayName()).isEqualTo("Ayşe Yılmaz");
    }

    @Test
    void changePasswordHashStoresTheNewHash() {
        AppUser user = new AppUser("ayse@ornek.com", "eski-ozet", "Ayşe", NOW);
        when(repository.findById(7L)).thenReturn(Optional.of(user));

        service.changePasswordHash(7L, "yeni-ozet");

        assertThat(user.getPasswordHash()).isEqualTo("yeni-ozet");
    }

    @Test
    void changingAnUnknownUserFails() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeDisplayName(99L, "Biri")).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(repository.existsByEmail("ayse@ornek.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("AYSE@ornek.com", "gizli-sifre-1", "Ayşe")))
                .isInstanceOf(EmailAlreadyUsedException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void emailNormalizationIsLocaleIndependent() {
        // Türkçe yerel ayarda "I".toLowerCase() → "ı" olur; Locale.ROOT bunu önlemelidir.
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));

        assertThat(UserService.normalizeEmail("ILGIN@ORNEK.COM")).isEqualTo("ilgin@ornek.com");
    }

    @Test
    void newUsersAreRegularUsersByDefault() {
        when(repository.existsByEmail("ayse@ornek.com")).thenReturn(false);
        when(repository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        AppUser user = service.register(new RegisterRequest("ayse@ornek.com", "gizli-sifre-1", "Ayşe"));

        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.isAdmin()).isFalse();
    }

    @Test
    void configuredAdminEmailRegistersAsAdminRegardlessOfCase() {
        when(repository.existsByEmail("yonetici@ornek.com")).thenReturn(false);
        when(repository.save(any(AppUser.class))).thenAnswer(inv -> inv.getArgument(0));

        AppUser user = service.register(new RegisterRequest(" YONETICI@ornek.com", "gizli-sifre-1", "Yönetici"));

        assertThat(user.getRole()).isEqualTo(Role.ADMIN);
    }
}
