package vn.songtu.clinic.domain.report;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Gộp ngày thành kỳ báo cáo. Tuần bắt đầu từ thứ hai. */
public enum Grouping {

    DAY, WEEK, MONTH;

    /** Ngày đầu của kỳ chứa ngày đã cho. */
    public LocalDate startOf(LocalDate day) {
        return switch (this) {
            case DAY -> day;
            case WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> day.withDayOfMonth(1);
        };
    }

    /** Mọi kỳ chạm vào khoảng ngày, kể cả kỳ không có số liệu. */
    public List<LocalDate> between(LocalDate from, LocalDate to) {
        List<LocalDate> out = new ArrayList<>();
        for (LocalDate d = startOf(from); !d.isAfter(to); d = switch (this) { case DAY -> d.plusDays(1); case WEEK -> d.plusWeeks(1); case MONTH -> d.plusMonths(1); }) out.add(d);
        return out;
    }
}
