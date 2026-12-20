package com.yesilim.user;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** Web oturumunda giriş yapmış kullanıcı. Entity yerine yalnızca gerekli alanları taşır. */
public final class AppUserPrincipal implements UserDetails {

    private final long id;
    private final String email;
    private final String passwordHash;
    private final String displayName;

    public AppUserPrincipal(long id, String email, String passwordHash, String displayName) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
    }

    public static AppUserPrincipal of(AppUser user) {
        return new AppUserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(), user.getDisplayName());
    }

    public long getId() { return id; }
    public String getDisplayName() { return displayName; }

    @Override
    public String getUsername() { return email; }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }
}
