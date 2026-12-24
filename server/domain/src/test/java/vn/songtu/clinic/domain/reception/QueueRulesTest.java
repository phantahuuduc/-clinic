package vn.songtu.clinic.domain.reception;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.reception.QueueRules.Place;

class QueueRulesTest {

    private static final Instant NINE = Instant.parse("2027-01-04T02:00:00Z");

    private static Instant m(int minutes) { return NINE.plusSeconds(minutes * 60L); }

    @Test
    @DisplayName("QT-11: trễ đúng 15 phút giữ thứ tự, 16 phút xếp theo giờ đến")
    void lateBoundary() {
        assertEquals(NINE, QueueRules.orderAt(NINE, m(-20), 15, 0));
        assertEquals(NINE, QueueRules.orderAt(NINE, m(15), 15, 0));
        assertEquals(m(16), QueueRules.orderAt(NINE, m(16), 15, 0));
    }

    @Test
    @DisplayName("TD-06: bác sĩ báo trễ 20 phút thì khách đến sau 30 phút vẫn không bị tính trễ")
    void delayExtendsGrace() {
        assertEquals(NINE, QueueRules.orderAt(NINE, m(30), 15, 20));
        assertEquals(m(36), QueueRules.orderAt(NINE, m(36), 15, 20));
    }

    @Test
    @DisplayName("QT-11: ưu tiên trước, rồi mốc giờ, số thứ tự chỉ phân định khi bằng giờ")
    void ordering() {
        Place late = new Place(false, m(10), 1);
        Place early = new Place(false, m(0), 9);
        Place priority = new Place(true, m(50), 12);
        Place tie = new Place(false, m(0), 8);
        assertEquals(List.of(priority, tie, early, late), Stream.of(late, early, priority, tie).sorted(QueueRules.ORDER).toList());
    }

    @Test
    @DisplayName("QT-11: khách chèn thêm đứng cuối hàng")
    void overbookedGoesLast() {
        var waiting = List.of(new Place(false, m(60), 1), new Place(false, m(30), 2));
        assertTrue(QueueRules.last(waiting, m(0)).isAfter(m(60)));
        assertEquals(m(90), QueueRules.last(waiting, m(90)));
        assertEquals(m(0), QueueRules.last(List.of(), m(0)));
    }

    private static List<Integer> afterReturn(List<Place> waiting) {
        Place back = new Place(false, QueueRules.afterNext(waiting, m(100)), 99);
        return Stream.concat(waiting.stream(), Stream.of(back)).sorted(QueueRules.ORDER).map(Place::number).toList();
    }

    @Test
    @DisplayName("QT-12: khách quay lại đứng ngay sau người kế tiếp, kể cả khi người kế tiếp là ưu tiên")
    void returningPatient() {
        assertEquals(List.of(99), afterReturn(List.of()));
        assertEquals(List.of(1, 99), afterReturn(List.of(new Place(false, m(0), 1))));
        assertEquals(List.of(1, 99, 2, 3), afterReturn(List.of(new Place(false, m(0), 1), new Place(false, m(20), 2), new Place(false, m(40), 3))));
        assertEquals(List.of(5, 99, 1), afterReturn(List.of(new Place(true, m(50), 5), new Place(false, m(0), 1))));
    }

    @Test
    @DisplayName("QT-13: ưu tiên theo tuổi phải khớp ngày sinh")
    void priorityByAge() {
        LocalDate today = LocalDate.of(2027, 1, 4);
        assertTrue(PriorityReason.UNDER_6.fits(today.minusYears(6).plusDays(1), today));
        assertFalse(PriorityReason.UNDER_6.fits(today.minusYears(6), today));
        assertTrue(PriorityReason.OVER_75.fits(today.minusYears(75), today));
        assertFalse(PriorityReason.OVER_75.fits(today.minusYears(75).plusDays(1), today));
        assertTrue(PriorityReason.PREGNANT.fits(today.minusYears(30), today));
        assertEquals("P2-07", QueueRules.label("P2", 7));
    }
}
