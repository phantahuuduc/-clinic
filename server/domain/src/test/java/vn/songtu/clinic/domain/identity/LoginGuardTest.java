package vn.songtu.clinic.domain.identity;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoginGuardTest {

    private static final Instant T0 = Instant.parse("2026-12-25T01:00:00Z");

    private static LoginGuard fail(LoginGuard g, int times, Instant at) {
        for (int i = 0; i < times; i++) g = g.afterFailure(at);
        return g;
    }

    @Test
    @DisplayName("QT-22: lần sai thứ 5 thì khóa đúng 15 phút rồi tự mở")
    void locksOnFifth() {
        assertFalse(fail(LoginGuard.CLEAR, 4, T0).lockedAt(T0));
        LoginGuard locked = fail(LoginGuard.CLEAR, 5, T0);
        assertTrue(locked.lockedAt(T0.plus(Duration.ofMinutes(15)).minusMillis(1)));
        assertFalse(locked.lockedAt(T0.plus(Duration.ofMinutes(15))));
    }

    @Test
    @DisplayName("QT-22: sai rải rác quá 15 phút thì đếm lại từ đầu")
    void windowResets() {
        LoginGuard g = fail(LoginGuard.CLEAR, 4, T0).afterFailure(T0.plus(Duration.ofMinutes(15)));
        assertEquals(1, g.failedCount());
    }

    @Test
    @DisplayName("QT-22: hết khóa mà sai tiếp thì chỉ tính là lần đầu")
    void afterLockStartsOver() {
        LoginGuard g = fail(LoginGuard.CLEAR, 5, T0).afterFailure(T0.plus(Duration.ofMinutes(16)));
        assertEquals(1, g.failedCount());
        assertNull(g.lockedUntil());
    }

    @Test
    void passwordPolicy() {
        assertTrue(PasswordPolicy.accepts("matkhau1"));
        assertFalse(PasswordPolicy.accepts("matkhau"));
        assertFalse(PasswordPolicy.accepts("12345678"));
        assertFalse(PasswordPolicy.accepts("a1"));
        assertFalse(PasswordPolicy.accepts(null));
        assertFalse(PasswordPolicy.accepts("a1" + "ệ".repeat(30)));
        assertThrows(RuntimeException.class, () -> {
            var c = new vn.songtu.clinic.domain.shared.Checks();
            PasswordPolicy.require(c, "x", "password");
            c.done();
        });
    }
}
