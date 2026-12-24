package vn.songtu.clinic.domain.identity;

import java.time.Duration;
import java.time.Instant;

/** QT-22: sai 5 lần trong 15 phút thì khóa 15 phút, tự mở. */
public record LoginGuard(int failedCount, Instant failedSince, Instant lockedUntil) {

    public static final int MAX_FAILURES = 5;
    public static final Duration WINDOW = Duration.ofMinutes(15);
    public static final LoginGuard CLEAR = new LoginGuard(0, null, null);

    public boolean lockedAt(Instant now) { return lockedUntil != null && now.isBefore(lockedUntil); }

    public LoginGuard afterFailure(Instant now) {
        boolean sameWindow = failedSince != null && now.isBefore(failedSince.plus(WINDOW)) && failedCount < MAX_FAILURES;
        int count = sameWindow ? failedCount + 1 : 1;
        Instant since = sameWindow ? failedSince : now;
        return new LoginGuard(count, since, count >= MAX_FAILURES ? now.plus(WINDOW) : null);
    }
}
