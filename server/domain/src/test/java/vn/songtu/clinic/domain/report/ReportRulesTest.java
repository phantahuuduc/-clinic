package vn.songtu.clinic.domain.report;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.review.ReviewWindow;

class ReportRulesTest {

    @Test
    @DisplayName("QT-A3: tuần bắt đầu thứ hai, tháng bắt đầu ngày 1, kỳ trống vẫn có mặt")
    void grouping() {
        LocalDate from = LocalDate.of(2027, 1, 30), to = LocalDate.of(2027, 2, 9);
        assertEquals(11, Grouping.DAY.between(from, to).size());
        assertEquals(List.of(LocalDate.of(2027, 1, 25), LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 8)), Grouping.WEEK.between(from, to));
        assertEquals(List.of(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1)), Grouping.MONTH.between(from, to));
    }

    @Test
    @DisplayName("QT-21: hạn viết 30 ngày, hạn sửa 24 giờ")
    void reviewWindow() {
        Instant done = Instant.parse("2027-01-04T03:00:00Z");
        assertTrue(ReviewWindow.isOpen(done, null, done.plus(Duration.ofDays(30)).minusMillis(1)));
        assertFalse(ReviewWindow.isOpen(done, null, done.plus(Duration.ofDays(30))));
        assertFalse(ReviewWindow.isOpen(done, done, done.plus(Duration.ofHours(24))));
    }
}
