package vn.songtu.clinic.domain.schedule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.shared.Checks;

/** Yêu cầu xếp ca: một ngày, hoặc lặp theo thứ trong tuần tới hết {@code until} (CT-01). */
public record ShiftPlan(String doctorId, String roomId, LocalDate from, LocalDate until, Set<DayOfWeek> weekdays,
                        LocalTime start, LocalTime end, int slotMinutes, Integer walkInLimit) {

    public static final int MAX_WEEKS = 8;

    public void check(LocalDate today) {
        new Checks().text(doctorId, "doctorId", "Bác sĩ", 13).text(roomId, "roomId", "Phòng", 13)
            .that(from != null && !from.isBefore(today), "from", "Ngày bắt đầu không được ở quá khứ.")
            .that(until == null || from == null || !until.isBefore(from) && !until.isAfter(from.plusWeeks(MAX_WEEKS)), "until", "Lặp tối đa " + MAX_WEEKS + " tuần.")
            .that(start != null && end != null && start.isBefore(end), "end", "Giờ kết thúc phải sau giờ bắt đầu.")
            .that(Slots.LENGTHS.contains(slotMinutes), "slotMinutes", "Khung giờ dài 15, 20 hoặc 30 phút.")
            .that(walkInLimit == null || walkInLimit >= 0 && walkInLimit <= 30, "walkInLimit", "Số khách chèn từ 0 đến 30.").done();
    }

    public List<LocalDate> dates() {
        if (until == null) return List.of(from);
        return from.datesUntil(until.plusDays(1)).filter(d -> weekdays == null || weekdays.isEmpty() || weekdays.contains(d.getDayOfWeek())).toList();
    }

    /** CT-03: ca phải nằm trong giờ mở cửa. Trả về lý do nếu không xếp được, null nếu được. */
    public String outsideOpeningHours(ClinicSettings settings, LocalDate date) {
        ClinicSettings.Hours h = settings.openingHours().get(date.getDayOfWeek());
        if (h == null) return "Phòng khám không mở cửa ngày này.";
        return start.isBefore(h.open()) || end.isAfter(h.close()) ? "Ngoài giờ mở cửa " + h.open() + "–" + h.close() + "." : null;
    }
}
