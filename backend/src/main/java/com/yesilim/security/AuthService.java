package com.yesilim.security;

import com.yesilim.user.AppUser;
import com.yesilim.user.UserService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** API girişi: e-posta ve şifreyi doğrular, başarılıysa token üretir. */
@Service
public class AuthService {

    static final String INVALID_CREDENTIALS = "E-posta veya şifre hatalı";

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final LoginAttemptGuard attemptGuard;
    /** Kullanıcı bulunamadığında da BCrypt karşılaştırması yapılır; yanıt süresinden e-postanın kayıtlı olup olmadığı anlaşılamaz. */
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
}
