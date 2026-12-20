package com.yesilim.security;

import com.yesilim.user.AppUserPrincipal;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Giriş yapmış kullanıcının kimliğini, hangi yöntemle giriş yaptığından bağımsız olarak verir:
 * API isteklerinde JWT'deki "uid" alanından, web oturumunda AppUserPrincipal'dan.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static long id(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwt) {
            Object uid = jwt.getToken().getClaims().get(TokenService.USER_ID_CLAIM);
            if (uid instanceof Number number) {
                return number.longValue();
            }
        } else if (authentication != null && authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            return principal.getId();
        }
        throw new AuthenticationCredentialsNotFoundException("Giriş yapmış kullanıcı bulunamadı");
    }
}
