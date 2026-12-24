package com.yesilim.security;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.exception.LoginLockedException;
import com.yesilim.model.AppUser;
import com.yesilim.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Mock
    private UserService userService;
    @Mock
    private TokenService tokenService;

    private LoginAttemptGuard attemptGuard;
    private AuthService authService;
    private AppUser user;

    @BeforeEach
    void setUp() {
        attemptGuard = new LoginAttemptGuard(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        authService = new AuthService(userService, encoder, tokenService, attemptGuard);
        user = new AppUser("ayse@ornek.com", encoder.encode("dogru-sifre-1"), "Ayşe", Instant.EPOCH);
    }

    @Test
    void correctCredentialsIssueToken() {
        TokenService.IssuedToken issued = new TokenService.IssuedToken("jwt", Instant.EPOCH);
        when(userService.findByEmail("ayse@ornek.com")).thenReturn(Optional.of(user));
        when(tokenService.issue(user)).thenReturn(issued);

        assertThat(authService.login("ayse@ornek.com", "dogru-sifre-1")).isSameAs(issued);
    }

    @Test
    void wrongPasswordIsRejected() {
        when(userService.findByEmail("ayse@ornek.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login("ayse@ornek.com", "yanlis-sifre"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(tokenService, never()).issue(any());
    }

    @Test
    void unknownEmailGetsSameErrorAsWrongPassword() {
        when(userService.findByEmail("yok@ornek.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login("yok@ornek.com", "herhangi-sifre"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage(AuthService.INVALID_CREDENTIALS);
        verify(tokenService, never()).issue(any());
    }

    @Test
    void repeatedWrongPasswordsLockTheAccountEvenForTheCorrectPassword() {
        when(userService.findByEmail("ayse@ornek.com")).thenReturn(Optional.of(user));
        for (int i = 0; i < LoginAttemptGuard.MAX_FAILURES; i++) {
            assertThatThrownBy(() -> authService.login("ayse@ornek.com", "yanlis-sifre"))
                    .isInstanceOf(BadCredentialsException.class);
        }

        assertThatThrownBy(() -> authService.login("ayse@ornek.com", "dogru-sifre-1"))
                .isInstanceOf(LoginLockedException.class);
        verify(tokenService, never()).issue(any());
    }

    @Test
    void unknownEmailsAreCountedTooSoTheLockDoesNotRevealRegisteredAccounts() {
        when(userService.findByEmail("yok@ornek.com")).thenReturn(Optional.empty());
        for (int i = 0; i < LoginAttemptGuard.MAX_FAILURES; i++) {
            assertThatThrownBy(() -> authService.login("yok@ornek.com", "herhangi-sifre"))
                    .isInstanceOf(BadCredentialsException.class);
        }

        assertThatThrownBy(() -> authService.login("yok@ornek.com", "herhangi-sifre"))
                .isInstanceOf(LoginLockedException.class);
    }

    @Test
    void successfulLoginClearsEarlierFailures() {
        when(userService.findByEmail("ayse@ornek.com")).thenReturn(Optional.of(user));
        when(tokenService.issue(user)).thenReturn(new TokenService.IssuedToken("jwt", Instant.EPOCH));
        for (int i = 0; i < LoginAttemptGuard.MAX_FAILURES - 1; i++) {
            assertThatThrownBy(() -> authService.login("ayse@ornek.com", "yanlis-sifre"))
                    .isInstanceOf(BadCredentialsException.class);
        }
        authService.login("ayse@ornek.com", "dogru-sifre-1");

        assertThatThrownBy(() -> authService.login("ayse@ornek.com", "yanlis-sifre"))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(authService.login("ayse@ornek.com", "dogru-sifre-1").value()).isEqualTo("jwt");
    }

    @Test
    void passwordIsChangedWhenCurrentPasswordIsCorrect() {
        when(userService.findById(7L)).thenReturn(Optional.of(user));

        authService.changePassword(7L, "dogru-sifre-1", "yepyeni-sifre-2");

        verify(userService).changePasswordHash(eq(7L), argThat(hash -> encoder.matches("yepyeni-sifre-2", hash)));
    }

    @Test
    void wrongCurrentPasswordIsAFieldErrorAndNothingChanges() {
        when(userService.findById(7L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.changePassword(7L, "yanlis-sifre", "yepyeni-sifre-2"))
                .isInstanceOf(InvalidFieldException.class)
                .hasMessage(AuthService.WRONG_CURRENT_PASSWORD)
                .extracting("field").isEqualTo("currentPassword");
        verify(userService, never()).changePasswordHash(anyLong(), anyString());
    }

    @Test
    void newPasswordMustDifferFromCurrent() {
        when(userService.findById(7L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.changePassword(7L, "dogru-sifre-1", "dogru-sifre-1"))
                .isInstanceOf(InvalidFieldException.class)
                .extracting("field").isEqualTo("newPassword");
        verify(userService, never()).changePasswordHash(anyLong(), anyString());
    }

    @Test
    void wrongCurrentPasswordsCountTowardsTheLoginLock() {
        when(userService.findById(7L)).thenReturn(Optional.of(user));
        for (int i = 0; i < LoginAttemptGuard.MAX_FAILURES; i++) {
            assertThatThrownBy(() -> authService.changePassword(7L, "tahmin", "yepyeni-sifre-2"))
                    .isInstanceOf(InvalidFieldException.class);
        }

        // Aynı sayaç: artık ne şifre değiştirilebilir ne de giriş yapılabilir (doğru şifreyle bile).
        assertThatThrownBy(() -> authService.changePassword(7L, "dogru-sifre-1", "yepyeni-sifre-2"))
                .isInstanceOf(LoginLockedException.class);
        assertThatThrownBy(() -> authService.login("ayse@ornek.com", "dogru-sifre-1"))
                .isInstanceOf(LoginLockedException.class);
    }
}
