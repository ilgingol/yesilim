package com.yesilim.user;

import com.yesilim.model.Location;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final AdminAccounts adminAccounts;

    public UserService(UserRepository repository, PasswordEncoder passwordEncoder, Clock clock,
                       AdminAccounts adminAccounts) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.adminAccounts = adminAccounts;
    }

    /**
     * E-postalar karşılaştırma ve saklama öncesinde normalize edilir.
     * Locale.ROOT, Türkçe yerel ayarda "I" harfinin "ı"ya dönüşmesini önler.
     */
    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public AppUser register(RegisterRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (repository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(email);
        }
        AppUser user = new AppUser(
                email,
                passwordEncoder.encode(request.getPassword()),
                request.getDisplayName().trim(),
                clock.instant());
        if (adminAccounts.isConfiguredAdmin(email)) {
            user.changeRole(Role.ADMIN);
        }
        return repository.save(user);
    }

    @Transactional(readOnly = true)
    public Optional<AppUser> findByEmail(String email) {
        return repository.findByEmail(normalizeEmail(email));
    }

    @Transactional(readOnly = true)
    public Optional<AppUser> findById(long id) {
        return repository.findById(id);
    }

    /** Kullanıcının hava durumu konumunu değiştirir. */
    @Transactional
    public AppUser changeLocation(long userId, Location location) {
        AppUser user = require(userId);
        user.changeLocation(location);
        return user;
    }

    /** Görünen adı değiştirir; baştaki ve sondaki boşluklar atılır. */
    @Transactional
    public AppUser changeDisplayName(long userId, String displayName) {
        AppUser user = require(userId);
        user.changeDisplayName(displayName.trim());
        return user;
    }

    /** Şifre özetini değiştirir. Mevcut şifrenin doğruluğu ve deneme sınırı AuthService'te denetlenir. */
    @Transactional
    public void changePasswordHash(long userId, String passwordHash) {
        require(userId).changePasswordHash(passwordHash);
    }

    private AppUser require(long userId) {
        return repository.findById(userId).orElseThrow(() -> new NoSuchElementException("Kullanıcı bulunamadı"));
    }
}
