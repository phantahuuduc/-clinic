package vn.songtu.clinic.application.identity.out;

import java.time.Instant;
import java.util.Optional;

public interface CodeStore {

    record Code(String id, String purpose, String subject, String codeHash, int attempts, Instant expiresAt, Instant usedAt) { }

    void insert(Code code);

    /** Mã mới nhất chưa dùng của một chủ thể, có khóa dòng. */
    Optional<Code> lockLatest(String purpose, String subject);

    Optional<Code> lockByHash(String purpose, String codeHash, Instant now);

    void countAttempt(String id);

    void markUsed(String id, Instant at);

    void invalidate(String purpose, String subject, Instant at);
}
