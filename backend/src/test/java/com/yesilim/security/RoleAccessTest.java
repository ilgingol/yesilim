package com.yesilim.security;

import com.yesilim.model.AppUser;
import com.yesilim.model.Role;
import com.yesilim.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Role bağlı uçların denetimi: rol token'dan değil, her istekte veritabanından okunur. Böylece rolü değişen
 * kullanıcı token'ının süresi dolmadan yeni yetkisine geçer.
 */
class RoleAccessTest {

    private static final Instant NOW = Instant.parse("2026-04-15T09:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final RoleAccess gardenerOnly = new RoleAccess(users, Role.GARDENER);

    private static JwtAuthenticationToken tokenFor(long userId) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").claim(TokenService.USER_ID_CLAIM, userId)
                .issuedAt(NOW).expiresAt(NOW.plusSeconds(60)).build();
        return new JwtAuthenticationToken(jwt, List.of()); // yetki listesiyle oluşturulan token "giriş yapmış" sayılır
    }

    private static AppUser withRole(Role role) {
        AppUser user = new AppUser("ali@ornek.com", "hash", "Ali", NOW);
        user.changeRole(role);
        return user;
    }

    @Test
    void userWithTheRequiredRoleInTheDatabaseIsAllowed() {
        when(users.findById(7L)).thenReturn(Optional.of(withRole(Role.GARDENER)));

        assertThat(gardenerOnly.hasRole(tokenFor(7L))).isTrue();
        verify(users).findById(7L);
    }

    @Test
    void roleChangedInTheDatabaseTakesEffectWithTheSameToken() {
        AppUser user = withRole(Role.GARDENER);
        when(users.findById(7L)).thenReturn(Optional.of(user));
        JwtAuthenticationToken token = tokenFor(7L);
        assertThat(gardenerOnly.hasRole(token)).isTrue();

        user.changeRole(Role.USER);

        assertThat(gardenerOnly.hasRole(token)).isFalse();
    }

    @Test
    void deletedUserOrOtherRoleIsDenied() {
        when(users.findById(7L)).thenReturn(Optional.of(withRole(Role.ADMIN)));
        when(users.findById(8L)).thenReturn(Optional.empty());

        assertThat(gardenerOnly.hasRole(tokenFor(7L))).as("yönetici bahçıvan uçlarını kullanamaz").isFalse();
        assertThat(gardenerOnly.hasRole(tokenFor(8L))).isFalse();
    }

    @Test
    void requestsWithoutAJwtAreDeniedWithoutQueryingTheDatabase() {
        TestingAuthenticationToken notJwt = new TestingAuthenticationToken("ali", "sifre", "ROLE_GARDENER");
        notJwt.setAuthenticated(true);

        assertThat(gardenerOnly.hasRole(null)).isFalse();
        assertThat(gardenerOnly.hasRole(notJwt)).as("token'daki rol yetkisi sayılmaz").isFalse();
        assertThat(gardenerOnly.check(() -> notJwt, null).isGranted()).isFalse();
        verify(users, never()).findById(anyLong());
    }
}
