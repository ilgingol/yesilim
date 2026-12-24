package com.yesilim.exception;

import java.time.Duration;

/** Çok fazla hatalı giriş denemesi nedeniyle hesap geçici olarak kilitlendiğinde fırlatılır (HTTP 429). */
public class LoginLockedException extends RuntimeException {

    private final Duration retryAfter;

    public LoginLockedException(Duration retryAfter) {
        super("Çok fazla hatalı giriş denemesi yapıldı. Lütfen " + minutes(retryAfter) + " dakika sonra tekrar deneyin.");
        this.retryAfter = retryAfter;
    }

    /** İstemcinin tekrar denemeden önce beklemesi gereken süre. */
    public Duration getRetryAfter() {
        return retryAfter;
    }

    /** Kalan süre dakikaya yukarı yuvarlanır ("0 dakika" yazılmaz). */
    private static long minutes(Duration d) {
        return Math.max(1, (d.getSeconds() + 59) / 60);
    }
}
