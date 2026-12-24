package vn.songtu.clinic.domain.booking;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.domain.booking.AppointmentStatus.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.shared.VnTime;

class BookingRulesTest {

    private static final LocalDate SATURDAY = LocalDate.of(2027, 1, 9);
    private static final ClinicSettings S = ClinicSettings.defaults();

    private static Instant t(LocalDate d, String time) { return VnTime.at(d, LocalTime.parse(time)); }

    @Test
    @DisplayName("SRS 3.2: đúng 8 bước chuyển hợp lệ trong 49 cặp trạng thái")
    void everyTransition() {
        Set<String> legal = Set.of("PENDING>CONFIRMED", "PENDING>CANCELLED", "CONFIRMED>CHECKED_IN", "CONFIRMED>CANCELLED", "CONFIRMED>NO_SHOW",
            "CHECKED_IN>IN_PROGRESS", "CHECKED_IN>CANCELLED", "IN_PROGRESS>COMPLETED");
        for (AppointmentStatus a : values()) for (AppointmentStatus b : values()) assertEquals(legal.contains(a + ">" + b), a.canBecome(b), a + ">" + b);
        assertTrue(COMPLETED.isFinal() && CANCELLED.isFinal() && NO_SHOW.isFinal());
        assertFalse(IN_PROGRESS.isFinal());
        assertTrue(PENDING.isUpcoming() && CONFIRMED.isUpcoming() && !CHECKED_IN.isUpcoming());
    }

    @Test
    @DisplayName("QT-06: hủy đúng 120 phút trước giờ khám thì được, 119 phút thì không")
    void cancelBoundary() {
        Instant start = t(SATURDAY, "10:00");
        assertTrue(BookingRules.canSelfChange(start.minus(Duration.ofMinutes(120)), start, 2));
        assertFalse(BookingRules.canSelfChange(start.minus(Duration.ofMinutes(119)), start, 2));
    }

    @Test
    @DisplayName("QT-05: hạn xác nhận chỉ tính giờ mở cửa, qua đêm, Chủ nhật và ngày nghỉ")
    void deadlineSkipsClosedTime() {
        Instant far = t(SATURDAY.plusDays(20), "10:00");
        assertEquals(t(SATURDAY, "11:00"), BookingRules.confirmDeadline(t(SATURDAY, "09:00"), far, S, d -> false));
        assertEquals(t(SATURDAY, "09:30"), BookingRules.confirmDeadline(t(SATURDAY, "05:00"), far, S, d -> false));
        assertEquals(t(SATURDAY.plusDays(2), "08:30"), BookingRules.confirmDeadline(t(SATURDAY, "19:00"), far, S, d -> false));
        assertEquals(t(SATURDAY.plusDays(3), "08:30"), BookingRules.confirmDeadline(t(SATURDAY, "19:00"), far, S, SATURDAY.plusDays(2)::equals));
        assertEquals(t(SATURDAY, "09:00").plus(Duration.ofHours(2)), BookingRules.confirmDeadline(t(SATURDAY, "09:00"), far, S, d -> true), "nghỉ dài vô hạn thì tính giờ thường");
    }

    @Test
    @DisplayName("QT-05: lịch gần giờ thì hạn là 60 phút trước giờ khám")
    void deadlineNearStart() {
        assertEquals(t(SATURDAY, "10:30"), BookingRules.confirmDeadline(t(SATURDAY, "09:20"), t(SATURDAY, "11:30"), S, d -> false));
    }
}
