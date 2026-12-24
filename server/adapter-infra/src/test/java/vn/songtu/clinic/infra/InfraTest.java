package vn.songtu.clinic.infra;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.identity.out.AccessTokens.Claims;
import vn.songtu.clinic.domain.shared.BusinessException;

class InfraTest {

    private static final Instant NOW = Instant.parse("2027-01-04T01:00:00Z");
    private static final String SECRET = "mot-bi-mat-chi-dung-trong-kiem-thu-0123456789";

    private static Clock at(Instant t) { return Clock.fixed(t, ZoneOffset.UTC); }

    @Test
    @DisplayName("Mã hóa: hai lần cho hai kết quả khác nhau, sửa một byte thì không giải được")
    void cipher() {
        AesFieldCipher c = new AesFieldCipher(Base64.getEncoder().encodeToString(new byte[32]));
        String a = c.encrypt("079190001234");
        assertNotEquals(a, c.encrypt("079190001234"));
        assertEquals("079190001234", c.decrypt(a));
        byte[] broken = Base64.getDecoder().decode(a);
        broken[broken.length - 1] ^= 1;
        assertThrows(IllegalStateException.class, () -> c.decrypt(Base64.getEncoder().encodeToString(broken)));
        assertThrows(IllegalArgumentException.class, () -> new AesFieldCipher("AAAA"));
    }

    @Test
    @DisplayName("Access token: hết hạn, sai khóa hoặc rác đều bị từ chối")
    void accessTokens() {
        String t = new JwtAccessTokens(SECRET, at(NOW)).issue(new Claims("U1", 3), NOW.plusSeconds(60));
        assertEquals(new Claims("U1", 3), new JwtAccessTokens(SECRET, at(NOW)).read(t).orElseThrow());
        assertTrue(new JwtAccessTokens(SECRET, at(NOW.plusSeconds(61))).read(t).isEmpty());
        assertTrue(new JwtAccessTokens(SECRET + "x", at(NOW)).read(t).isEmpty());
        assertTrue(new JwtAccessTokens(SECRET, at(NOW)).read("rac").isEmpty());
        assertTrue(new JwtAccessTokens(SECRET, at(NOW)).read("").isEmpty());
    }

    @Test
    void passwordHasher() {
        BcryptPasswordHasher h = new BcryptPasswordHasher(4);
        assertTrue(h.matches("matkhau1", h.hash("matkhau1")));
        assertFalse(h.matches("matkhau2", h.hash("matkhau1")));
    }

    @Test
    @DisplayName("Giới hạn tần suất theo cửa sổ trượt, mỗi khóa riêng")
    void rateLimiter() {
        Instant[] now = {NOW};
        Clock clock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId z) { return this; }
            @Override public Instant instant() { return now[0]; }
        };
        MemoryRateLimiter limiter = new MemoryRateLimiter(clock);
        limiter.take("a", 2, Duration.ofMinutes(1));
        now[0] = NOW.plusSeconds(30);
        limiter.take("a", 2, Duration.ofMinutes(1));
        assertEquals("RATE_LIMITED", assertThrows(BusinessException.class, () -> limiter.take("a", 2, Duration.ofMinutes(1))).code());
        limiter.take("b", 2, Duration.ofMinutes(1));
        now[0] = NOW.plusSeconds(60);
        assertDoesNotThrow(() -> limiter.take("a", 2, Duration.ofMinutes(1)));
    }
}
