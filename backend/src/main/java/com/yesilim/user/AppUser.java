package com.yesilim.user;

import com.yesilim.model.Location;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Uygulama kullanıcısı. Şema: db/migration/V2__kullanici_ve_bitki_sahipligi.sql */
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Küçük harfe çevrilmiş e-posta adresi; benzersizdir. */
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** BCrypt özeti. Şifrenin kendisi hiçbir yerde saklanmaz. */
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Hava tahmininin alındığı konum. */
    @Embedded
    private Location location = Location.DEFAULT;

    /** Kullanıcı şehrini kendisi seçti mi (V12)? Seçmediyse arayüz varsayılan şehri onaylamasını ister. */
    @Column(name = "location_chosen", nullable = false)
    private boolean locationChosen;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role = Role.USER;

    protected AppUser() {
    }

    public AppUser(String email, String passwordHash, String displayName, Instant createdAt) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public Instant getCreatedAt() { return createdAt; }
    public Location getLocation() { return location; }
    public Role getRole() { return role; }
    public boolean isLocationChosen() { return locationChosen; }
    public boolean isAdmin() { return role == Role.ADMIN; }
    public boolean hasRole(Role role) { return this.role == role; }

    public void changeRole(Role role) {
        this.role = role;
    }

    public void changeDisplayName(String displayName) {
        this.displayName = displayName;
    }

    /** Yeni şifrenin BCrypt özetini kaydeder; özet AuthService'te üretilir. */
    public void changePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void changeLocation(Location location) {
        this.location = location;
        this.locationChosen = true;
    }
}
