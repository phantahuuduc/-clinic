package vn.songtu.clinic.infra;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import vn.songtu.clinic.application.shared.out.RateLimiter;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.BusinessException.Kind;

/** Cửa sổ trượt trong bộ nhớ. Đủ dùng vì hệ thống chạy đúng một máy chủ (SDS 7.1). */
public final class MemoryRateLimiter implements RateLimiter {

    private record Hits(Deque<Instant> times, Duration window) { }

    private static final int SWEEP_ABOVE = 10_000;

    private final Map<String, Hits> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public MemoryRateLimiter(Clock clock) { this.clock = clock; }

    @Override
    public void take(String key, int limit, Duration window) {
        Instant now = clock.instant();
        boolean[] refused = {false};
        hits.compute(key, (k, old) -> {
            Hits h = old == null ? new Hits(new ArrayDeque<>(), window) : old;
            expire(h, now);
            if (h.times().size() >= limit) refused[0] = true;
            else h.times().addLast(now);
            return h;
        });
        if (hits.size() > SWEEP_ABOVE) hits.keySet().forEach(k -> hits.computeIfPresent(k, (x, h) -> { expire(h, now); return h.times().isEmpty() ? null : h; }));
        if (refused[0]) throw BusinessException.of(Kind.TOO_MANY, "RATE_LIMITED", "Bạn thao tác quá nhanh. Đợi một lát rồi thử lại.");
    }

    private static void expire(Hits h, Instant now) {
        while (!h.times().isEmpty() && !h.times().peekFirst().isAfter(now.minus(h.window()))) h.times().removeFirst();
    }
}
