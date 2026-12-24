package vn.songtu.clinic.domain.booking;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.function.Predicate;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.shared.VnTime;

/** Các mốc thời gian của lịch hẹn: QT-04, QT-05, QT-06. */
public final class BookingRules {

    /** Lịch chờ xác nhận phải được duyệt chậm nhất 60 phút trước giờ khám. */
    private static final Duration LAST_CALL = Duration.ofMinutes(60);
    private static final int SEARCH_DAYS = 60;

    private BookingRules() { }

    /** QT-06: đúng 120 phút trước giờ khám thì được, 119 phút thì không. */
    public static Instant changeBefore(Instant startAt, int cancelHours) { return startAt.minus(Duration.ofHours(cancelHours)); }

    public static boolean canSelfChange(Instant now, Instant startAt, int cancelHours) { return !now.isAfter(changeBefore(startAt, cancelHours)); }

    /** QT-05: mốc sớm hơn giữa N giờ mở cửa sau khi đặt và 60 phút trước giờ khám. */
    public static Instant confirmDeadline(Instant now, Instant startAt, ClinicSettings settings, Predicate<LocalDate> holiday) {
        Instant byOpening = afterOpenHours(now, Duration.ofHours(settings.rules().confirmHours()), settings, holiday);
        Instant byStart = startAt.minus(LAST_CALL);
        return byOpening.isBefore(byStart) ? byOpening : byStart;
    }

    /** Cộng một khoảng thời gian nhưng chỉ tính lúc phòng khám mở cửa. */
    static Instant afterOpenHours(Instant from, Duration amount, ClinicSettings settings, Predicate<LocalDate> holiday) {
        Duration left = amount;
        LocalDate day = VnTime.date(from);
        for (int i = 0; i < SEARCH_DAYS; i++, day = day.plusDays(1)) {
            ClinicSettings.Hours h = settings.openingHours().get(day.getDayOfWeek());
            if (h == null || holiday.test(day)) continue;
            Instant open = VnTime.at(day, h.open());
            Instant close = VnTime.at(day, h.close());
            Instant start = from.isAfter(open) ? from : open;
            if (!start.isBefore(close)) continue;
            Duration today = Duration.between(start, close);
            if (left.compareTo(today) <= 0) return start.plus(left);
            left = left.minus(today);
        }
        return from.plus(amount);
    }
}
