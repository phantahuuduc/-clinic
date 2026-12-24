package vn.songtu.clinic.application.shared.out;

import java.time.Duration;

public interface RateLimiter {

    /** Ném lỗi RATE_LIMITED khi {@code key} đã dùng hết {@code limit} lượt trong {@code window}. */
    void take(String key, int limit, Duration window);
}
