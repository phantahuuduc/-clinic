package vn.songtu.clinic.application.booking;

import java.time.Instant;
import java.util.function.Supplier;
import vn.songtu.clinic.application.booking.out.IdempotencyStore;
import vn.songtu.clinic.application.shared.Secrets;
import vn.songtu.clinic.domain.shared.BusinessException;

/** Bọc một thao tác tạo mới bằng khóa chống lặp. Phải gọi trong giao dịch. */
public final class Idempotent {

    private Idempotent() { }

    public static String run(IdempotencyStore store, String userId, String key, Object request, Instant now, Supplier<String> create) {
        if (key == null || key.isBlank() || key.length() > 80) throw BusinessException.invalid("IDEMPOTENCY_KEY", "Thiếu Idempotency-Key.");
        String hash = Secrets.hash(request.toString());
        var previous = store.claim(userId, key, hash, now);
        if (previous.isPresent()) {
            if (!previous.get().requestHash().equals(hash)) throw BusinessException.conflict("IDEMPOTENCY_KEY", "Khóa này đã dùng cho một yêu cầu khác.");
            return previous.get().resultId();
        }
        String id = create.get();
        store.complete(userId, key, id);
        return id;
    }
}
