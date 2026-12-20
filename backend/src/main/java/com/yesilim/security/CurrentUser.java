package com.yesilim.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Giriş yapmış kullanıcının kimliğini JWT'deki "uid" alanından okur. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static long id(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwt
                && jwt.getToken().getClaims().get(TokenService.USER_ID_CLAIM) instanceof Number uid) {
            return uid.longValue();
        }
        throw new AuthenticationCredentialsNotFoundException("Giriş yapmış kullanıcı bulunamadı");
    }
}
