package vn.songtu.clinic.bootstrap;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Đồng hồ dời được, chỉ có khi chạy DEMO=true: nhờ nó dữ liệu mẫu được tạo qua ca sử dụng thật ở thời điểm trong quá khứ. */
final class DemoClock extends Clock {

    private volatile Duration offset = Duration.ZERO;

    void moveTo(Instant at) { offset = Duration.between(Instant.now(), at); }

    @Override public Instant instant() { return Instant.now().plus(offset); }

    @Override public ZoneId getZone() { return ZoneOffset.UTC; }

    @Override public Clock withZone(ZoneId zone) { return this; }
}
