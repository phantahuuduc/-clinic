package vn.songtu.clinic.infra;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import vn.songtu.clinic.application.identity.out.AccessTokens;

/** JWT ký HMAC. Vai trò không nằm trong token mà đọc từ CSDL, nên đổi hay khóa tài khoản có hiệu lực ngay. */
public final class JwtAccessTokens implements AccessTokens {

    private final SecretKey key;
    private final Clock clock;

    public JwtAccessTokens(String secret, Clock clock) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    @Override
    public String issue(AccessTokens.Claims claims, Instant expiresAt) {
        return Jwts.builder().subject(claims.userId()).claim("epoch", claims.epoch()).expiration(Date.from(expiresAt)).signWith(key).compact();
    }

    @Override
    public Optional<AccessTokens.Claims> read(String token) {
        try {
            var c = Jwts.parser().verifyWith(key).clock(() -> Date.from(clock.instant())).build().parseSignedClaims(token).getPayload();
            return Optional.of(new AccessTokens.Claims(c.getSubject(), c.get("epoch", Integer.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
