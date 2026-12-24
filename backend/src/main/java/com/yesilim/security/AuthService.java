package com.yesilim.security;

import com.yesilim.exception.InvalidFieldException;
import com.yesilim.model.AppUser;
import com.yesilim.service.UserService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.NoSuchElementException;
import java.util.Optional;

/** API girişi: e-posta ve şifreyi doğrular, başarılıysa token üretir. */
@Service
public class AuthService {

    static final String INVALID_CREDENTIALS = "E-posta veya şifre hatalı";
    static final String WRONG_CURRENT_PASSWORD = "Mevcut şifre yanlış";

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final LoginAttemptGuard attemptGuard;
    /**
     * Kullanıcı bulunamadığında da BCrypt karşılaştırması yapılır; yanıt süresinden e-postanın kayıtlı olup olmadığı
     * anlaşılamaz.
     */
    private final String dummyHash;

    public AuthService(UserService userService, PasswordEncoder passwordEncoder, TokenService tokenService,
                       LoginAttemptGuard attemptGuard) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.attemptGuard = attemptGuard;
        this.dummyHash = passwordEncoder.encode("zamanlama-saldirisina-karsi-sahte-sifre");
    }

    /**
     * @throws LoginLockedException çok fazla hatalı deneme yapıldıysa (şifre hiç denetlenmez)
     * @throws BadCredentialsException e-posta veya şifre hatalıysa
     */
    public TokenService.IssuedToken login(String email, String password) {
        attemptGuard.checkAllowed(email);
        Optional<AppUser> user = userService.findByEmail(email);
        String hash = user.map(AppUser::getPasswordHash).orElse(dummyHash);
        boolean matches = password != null && passwordEncoder.matches(password, hash);
        if (user.isEmpty() || !matches) {
            attemptGuard.recordFailure(email);
            // Hangi bilginin hatalı olduğu bilerek söylenmez (kullanıcı adı tahminini zorlaştırır).
            throw new BadCredentialsException(INVALID_CREDENTIALS);
        }
        attemptGuard.recordSuccess(email);
        return tokenService.issue(user.get());
    }

    /**
     * Şifreyi değiştirir. Yanlış girilen mevcut şifre, girişteki hatalı denemelerle aynı sayaca yazılır; böylece
     * açık kalmış bir oturumdan şifre tahmin edilemez.
     *
     * @throws LoginLockedException çok fazla hatalı deneme yapıldıysa
     * @throws InvalidFieldException mevcut şifre yanlışsa veya yeni şifre eskisiyle aynıysa
     */
    public void changePassword(long userId, String currentPassword, String newPassword) {
        AppUser user = userService.findById(userId).orElseThrow(() -> new NoSuchElementException("Kullanıcı bulunamadı"));
        String email = user.getEmail();
        attemptGuard.checkAllowed(email);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            attemptGuard.recordFailure(email);
            throw new InvalidFieldException("currentPassword", WRONG_CURRENT_PASSWORD);
        }
        attemptGuard.recordSuccess(email);
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new InvalidFieldException("newPassword", "Yeni şifre mevcut şifreyle aynı olamaz");
        }
        userService.changePasswordHash(userId, passwordEncoder.encode(newPassword));
    }
}
