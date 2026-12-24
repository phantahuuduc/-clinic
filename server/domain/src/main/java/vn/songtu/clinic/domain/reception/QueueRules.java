package vn.songtu.clinic.domain.reception;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** Thứ tự gọi khách (QT-11, QT-12). */
public final class QueueRules {

    /** Phần của một phiếu quyết định chỗ đứng. */
    public record Place(boolean priority, Instant orderAt, int number) { }

    /** Ưu tiên trước, rồi mốc giờ, rồi số. */
    public static final Comparator<Place> ORDER = Comparator.comparing((Place p) -> !p.priority()).thenComparing(Place::orderAt).thenComparing(Place::number);

    private QueueRules() { }

    /** Đến đúng hẹn thì đứng theo giờ hẹn; trễ quá mức cho phép thì theo giờ tiếp đón. Phút báo trễ của bác sĩ được cộng vào. */
    public static Instant orderAt(Instant startAt, Instant checkedInAt, int graceMinutes, int delayMinutes) {
        return checkedInAt.isAfter(startAt.plus(Duration.ofMinutes((long) graceMinutes + delayMinutes))) ? checkedInAt : startAt;
    }

    /** Khách chèn thêm đứng sau mọi người đang chờ. */
    public static Instant last(List<Place> waiting, Instant now) {
        return waiting.stream().map(Place::orderAt).max(Comparator.naturalOrder()).filter(t -> !t.isBefore(now)).map(t -> t.plusSeconds(1)).orElse(now);
    }

    /** Khách quay lại (sau khi bị bỏ qua hoặc có kết quả) đứng ngay sau người kế tiếp. */
    public static Instant afterNext(List<Place> waiting, Instant now) {
        List<Place> line = waiting.stream().sorted(ORDER).toList();
        if (line.isEmpty()) return now;
        Place next = line.getFirst();
        Instant after = line.stream().skip(1).filter(p -> !p.priority()).map(Place::orderAt).findFirst().map(t -> t.minusMillis(1)).orElse(null);
        if (after == null || !next.priority() && !after.isAfter(next.orderAt())) return next.orderAt().plusMillis(1);
        return after;
    }

    /** P2-07. */
    public static String label(String roomCode, int number) { return roomCode + "-" + String.format("%02d", number); }
}
