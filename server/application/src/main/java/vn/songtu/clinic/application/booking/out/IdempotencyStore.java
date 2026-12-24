package vn.songtu.clinic.application.booking.out;

import java.time.Instant;
import java.util.Optional;

/** Bấm hai lần hoặc mạng gửi lại thì chỉ làm một lần (UC-01). */
public interface IdempotencyStore {

    record Entry(String requestHash, String resultId) { }

    /** Giữ khóa trong giao dịch hiện tại. Có kết quả nghĩa là khóa đã được dùng; lượt sau phải chờ lượt trước xong. */
    Optional<Entry> claim(String userId, String key, String requestHash, Instant now);

    void complete(String userId, String key, String resultId);

    int deleteBefore(Instant at);
}
