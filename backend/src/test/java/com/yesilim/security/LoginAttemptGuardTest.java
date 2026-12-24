package com.yesilim.security;

import com.yesilim.exception.LoginLockedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptGuardTest {

    private static final String EMAIL = "ayse@ornek.com";

    private MutableClock clock;
    private LoginAttemptGuard guard;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-04-15T09:00:00Z"));
        guard = new LoginAttemptGuard(clock);
    }

    @Test
    void fewerFailuresThanTheLimitDoNotLock() {
        fail(LoginAttemptGuard.MAX_FAILURES - 1);

        assertThatCode(() -> guard.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void reachingTheLimitLocksTheAccount() {
        fail(LoginAttemptGuard.MAX_FAILURES);

        assertThatThrownBy(() -> guard.checkAllowed(EMAIL))
                .isInstanceOf(LoginLockedException.class)
                .hasMessageContaining("15 dakika")
                .extracting(e -> ((LoginLockedException) e).getRetryAfter())
                .isEqualTo(LoginAttemptGuard.LOCK_DURATION);
    }

    @Test
    void lockEndsAfterLockDuration() {
        fail(LoginAttemptGuard.MAX_FAILURES);

        clock.advance(LoginAttemptGuard.LOCK_DURATION.minusSeconds(1));
        assertThatThrownBy(() -> guard.checkAllowed(EMAIL))
                .isInstanceOf(LoginLockedException.class)
                .hasMessageContaining("1 dakika");

        clock.advance(Duration.ofSeconds(1));
        assertThatCode(() -> guard.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void afterLockExpiresCountingStartsAgain() {
        fail(LoginAttemptGuard.MAX_FAILURES);
        clock.advance(LoginAttemptGuard.LOCK_DURATION);

        fail(1);

        assertThatCode(() -> guard.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void failuresOutsideTheWindowAreForgotten() {
        fail(LoginAttemptGuard.MAX_FAILURES - 1);
        clock.advance(LoginAttemptGuard.WINDOW.plusSeconds(1));

        fail(1);

        assertThatCode(() -> guard.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void successfulLoginResetsTheCounter() {
        fail(LoginAttemptGuard.MAX_FAILURES - 1);
        guard.recordSuccess(EMAIL);

        fail(LoginAttemptGuard.MAX_FAILURES - 1);

        assertThatCode(() -> guard.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void emailIsComparedCaseInsensitively() {
        for (int i = 0; i < LoginAttemptGuard.MAX_FAILURES; i++) {
            guard.recordFailure(i % 2 == 0 ? " AYSE@Ornek.com " : EMAIL);
        }

        assertThatThrownBy(() -> guard.checkAllowed("Ayse@ornek.COM")).isInstanceOf(LoginLockedException.class);
    }

    @Test
    void otherAccountsAreNotAffected() {
        fail(LoginAttemptGuard.MAX_FAILURES);

        assertThatCode(() -> guard.checkAllowed("mehmet@ornek.com")).doesNotThrowAnyException();
    }

    @Test
    void expiredEntriesAreCleanedUpWhenManyAccumulate() {
        for (int i = 0; i <= LoginAttemptGuard.CLEANUP_THRESHOLD; i++) {
            guard.recordFailure("eski" + i + "@ornek.com");
        }
        clock.advance(LoginAttemptGuard.WINDOW.plusSeconds(1));

        guard.recordFailure("yeni@ornek.com");

        assertThat(guard.trackedCount()).isEqualTo(1);
    }

    @Test
    void resetClearsAllCounters() {
        fail(LoginAttemptGuard.MAX_FAILURES);

        guard.reset();

        assertThatCode(() -> guard.checkAllowed(EMAIL)).doesNotThrowAnyException();
    }

    private void fail(int times) {
        for (int i = 0; i < times; i++) {
            guard.recordFailure(EMAIL);
        }
    }

    /** Testte zamanı ileri sarmak için. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
