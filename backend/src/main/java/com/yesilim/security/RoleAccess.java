package com.yesilim.security;

import com.yesilim.model.Role;
import com.yesilim.repository.UserRepository;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.function.Supplier;

/**
 * Role bağlı uçların yetki denetimi. Rol token'a yazılmaz; her istekte veritabanından okunur. Böylece rolü
 * değiştirilen kullanıcı, elindeki token'ın süresi (8 saat) dolmasını beklemeden yeni yetkisine geçer. Ek sorgu
 * yalnızca role bağlı uçlarda yapılır.
 */
public class RoleAccess implements AuthorizationManager<RequestAuthorizationContext> {

    private final UserRepository userRepository;
    private final Role required;

    public RoleAccess(UserRepository userRepository, Role required) {
        this.userRepository = userRepository;
        this.required = required;
    }

    @Override
    @SuppressWarnings("deprecation") // Spring Security 6.4+: authorize() varsayılan olarak check()'i çağırır.
    public AuthorizationDecision check(Supplier<Authentication> authentication, RequestAuthorizationContext context) {
        return new AuthorizationDecision(hasRole(authentication.get()));
    }

    boolean hasRole(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken) || !authentication.isAuthenticated()) {
            return false;
        }
        long userId = CurrentUser.id(authentication);
        return userRepository.findById(userId).map(user -> user.hasRole(required)).orElse(false);
    }
}
