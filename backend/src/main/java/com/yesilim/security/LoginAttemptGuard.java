package com.yesilim.security;

import com.yesilim.exception.LoginLockedException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Kaba kuvvet (brute force) saldırısına karşı giriş denemesi sınırı.
 * <p>
 * Aynı e-posta için {@link #MAX_FAILURES} hatalı deneme {@link #WINDOW} içinde yapılırsa hesap
 * {@link #LOCK_DURATION} boyunca girişe kapatılır. Kilit sürerken doğru şifre de kabul edilmez;
 * aksi hâlde saldırgan denemeye devam edip doğru şifreyi bulduğunu anlayabilirdi.
 * Başarılı giriş sayacı sıfırlar.
 * <p>
 * Sayaçlar bellekte tutulur (tek sunucu için yeterli). Kayıtlı olmayan e-postalar da sayılır;
 * böylece yanıt, e-postanın kayıtlı olup olmadığını ele vermez. Bellek şişmesin diye
 * süresi dolmuş kayıtlar düzenli olarak temizlenir. Saat {@link Clock} ile verilir, testlerde sabitlenir.
 */
@Component
public class LoginAttemptGuard {

    public static final int MAX_FAILURES = 5;
    public static final Duration WINDOW = Duration.ofMinutes(15);
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    /** Bu kadar kayıt birikince süresi dolanlar silinir. */
    static final int CLEANUP_THRESHOLD = 10_000;

    private final Clock clock;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public LoginAttemptGuard(Clock clock) {
        this.clock = clock;
    }

    /** Hesap kilitliyse {@link LoginLockedException} fırlatır. */
    public void checkAllowed(String email) {
        Attempts current = attempts.get(key(email));
        Instant now = clock.instant();
        if (current != null && current.lockedUntil() != null && now.isBefore(current.lockedUntil())) {
            throw new LoginLockedException(Duration.between(now, current.lockedUntil()));
        }
    }

    /** Hatalı bir denemeyi kaydeder; sınır aşıldıysa hesabı kilitler. */
    public void recordFailure(String email) {
        Instant now = clock.instant();
        attempts.compute(key(email), (k, current) -> next(current, now));
        if (attempts.size() > CLEANUP_THRESHOLD) {
            removeExpired(now);
        }
    }

    /** Başarılı girişte sayaç sıfırlanır. */
    public void recordSuccess(String email) {
        attempts.remove(key(email));
    }

    /** Testler için: tüm sayaçları siler. */
    public void reset() {
        attempts.clear();
    }

    int trackedCount() {
        return attempts.size();
    }

    private static Attempts next(Attempts current, Instant now) {
        boolean fresh = current == null
                || now.isAfter(current.windowStart().plus(WINDOW))
                || (current.lockedUntil() != null && !now.isBefore(current.lockedUntil()));
        int failures = fresh ? 1 : current.failures() + 1;
        Instant windowStart = fresh ? now : current.windowStart();
        Instant lockedUntil = failures >= MAX_FAILURES ? now.plus(LOCK_DURATION) : null;
        return new Attempts(failures, windowStart, lockedUntil);
    }

    private void removeExpired(Instant now) {
        attempts.values().removeIf(a -> now.isAfter(a.windowStart().plus(WINDOW))
                && (a.lockedUntil() == null || !now.isBefore(a.lockedUntil())));
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private record Attempts(int failures, Instant windowStart, Instant lockedUntil) {
    }
}
