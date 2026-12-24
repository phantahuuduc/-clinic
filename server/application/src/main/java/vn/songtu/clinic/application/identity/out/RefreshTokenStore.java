package vn.songtu.clinic.application.identity.out;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenStore {

    record RefreshToken(String id, String userId, String tokenHash, String familyId, Instant expiresAt, Instant rotatedAt, Instant revokedAt) { }

    void insert(RefreshToken token);

    Optional<RefreshToken> lockByHash(String hash);

    void markRotated(String id, Instant at);

    void revokeFamily(String familyId, Instant at);

    void revokeAll(String userId, Instant at);
}
