package vn.songtu.clinic.domain.schedule;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Chia ca thành khung và ghép khung liên tiếp cho dịch vụ dài (QT-03). */
public final class Slots {

    public static final Set<Integer> LENGTHS = Set.of(15, 20, 30);

    /** Một khung giờ, đủ để ghép liên tiếp. */
    public record Slot(String id, String shiftId, Instant startAt, Instant endAt) { }

    private Slots() { }

    /** Khung cuối phải nằm trọn trong ca. */
    public static List<Instant> starts(Instant start, Instant end, int slotMinutes) {
        Duration step = Duration.ofMinutes(slotMinutes);
        List<Instant> out = new ArrayList<>();
        for (Instant t = start; !t.plus(step).isAfter(end); t = t.plus(step)) out.add(t);
        return out;
    }

    /** Số khung liên tiếp = làm tròn lên (thời lượng ÷ độ dài khung). */
    public static int unitsFor(int durationMinutes, int slotMinutes) { return Math.max(1, Math.ceilDiv(durationMinutes, slotMinutes)); }

    /** Mọi nhóm khung liền nhau, cùng ca, đủ dài cho dịch vụ. {@code open} đã xếp theo giờ bắt đầu. */
    public static List<List<Slot>> runs(List<Slot> open, int durationMinutes) {
        List<List<Slot>> out = new ArrayList<>();
        for (int i = 0; i < open.size(); i++) {
            Slot first = open.get(i);
            int units = unitsFor(durationMinutes, (int) Duration.between(first.startAt(), first.endAt()).toMinutes());
            if (i + units > open.size()) continue;
            List<Slot> run = open.subList(i, i + units);
            if (contiguous(run)) out.add(List.copyOf(run));
        }
        return out;
    }

    private static boolean contiguous(List<Slot> run) {
        for (int i = 1; i < run.size(); i++) {
            if (!run.get(i).startAt().equals(run.get(i - 1).endAt()) || !run.get(i).shiftId().equals(run.get(i - 1).shiftId())) return false;
        }
        return true;
    }
}
