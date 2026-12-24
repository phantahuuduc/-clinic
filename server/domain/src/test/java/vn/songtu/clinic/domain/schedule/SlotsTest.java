package vn.songtu.clinic.domain.schedule;

import static org.junit.jupiter.api.Assertions.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.schedule.Slots.Slot;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.VnTime;

class SlotsTest {

    private static final LocalDate DAY = LocalDate.of(2027, 1, 4);

    private static Instant t(String hhmm) { return VnTime.at(DAY, LocalTime.parse(hhmm)); }

    private static Slot slot(String shift, String from, String to) { return new Slot(shift + from, shift, t(from), t(to)); }

    @Test
    @DisplayName("QT-03: khung cuối phải nằm trọn trong ca")
    void lastSlotFits() {
        assertEquals(List.of(t("07:30"), t("07:50"), t("08:10")), Slots.starts(t("07:30"), t("08:40"), 20));
        assertEquals(List.of(), Slots.starts(t("07:30"), t("07:40"), 15));
    }

    @Test
    @DisplayName("QT-03: số khung = làm tròn lên thời lượng chia độ dài khung")
    void units() {
        assertEquals(3, Slots.unitsFor(60, 20));
        assertEquals(2, Slots.unitsFor(31, 30));
        assertEquals(1, Slots.unitsFor(10, 30));
    }

    @Test
    @DisplayName("QT-03: dịch vụ 60 phút, chỉ còn 2 khung 20 phút liền nhau thì không hiện giờ")
    void notEnoughConsecutive() {
        var open = List.of(slot("A", "08:00", "08:20"), slot("A", "08:20", "08:40"), slot("A", "09:00", "09:20"));
        assertTrue(Slots.runs(open, 60).isEmpty());
        assertEquals(1, Slots.runs(open, 40).size());
        assertEquals(3, Slots.runs(open, 20).size());
    }

    @Test
    @DisplayName("QT-03: không vắt qua hai ca dù giờ liền nhau")
    void doesNotCrossShifts() {
        assertTrue(Slots.runs(List.of(slot("A", "08:00", "08:30"), slot("B", "08:30", "09:00")), 60).isEmpty());
    }

    private static ShiftPlan plan(LocalDate until, Set<DayOfWeek> days, String start, String end) {
        return new ShiftPlan("D", "R", DAY, until, days, LocalTime.parse(start), LocalTime.parse(end), 30, null);
    }

    @Test
    @DisplayName("CT-01: lặp theo thứ, tối đa 8 tuần")
    void recurrence() {
        assertEquals(List.of(DAY), plan(null, null, "08:00", "11:00").dates());
        assertEquals(List.of(DAY, DAY.plusDays(2), DAY.plusDays(7)), plan(DAY.plusDays(8), Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), "08:00", "11:00").dates());
        assertDoesNotThrow(() -> plan(DAY.plusWeeks(8), null, "08:00", "11:00").check(DAY));
        var e = assertThrows(BusinessException.class, () -> plan(DAY.plusWeeks(8).plusDays(1), null, "11:00", "08:00").check(DAY.plusDays(1)));
        assertEquals(Set.of("until", "end", "from"), e.fields().keySet());
    }

    @Test
    @DisplayName("CT-03: ca phải nằm trong giờ mở cửa")
    void openingHours() {
        var s = ClinicSettings.defaults();
        assertNull(plan(null, null, "07:30", "20:00").outsideOpeningHours(s, DAY));
        assertNotNull(plan(null, null, "07:29", "11:00").outsideOpeningHours(s, DAY));
        assertNotNull(plan(null, null, "08:00", "11:00").outsideOpeningHours(s, DAY.plusDays(6)));
    }
}
