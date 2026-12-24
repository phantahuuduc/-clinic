package vn.songtu.clinic.application.identity.out;

import java.time.Instant;
import java.util.Optional;

public interface AccessTokens {

    record Claims(String userId, int epoch) { }

    String issue(Claims claims, Instant expiresAt);

    /** Rỗng nếu chữ ký sai hoặc đã hết hạn. */
    Optional<Claims> read(String token);
}
