package vn.songtu.clinic.domain.clinic;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.Map;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Text;

/** Thông tin phòng khám và mọi con số in đậm ở mục 4 của SRS. Chủ phòng khám đổi được. */
public record ClinicSettings(Info info, Map<DayOfWeek, Hours> openingHours, Rules rules) {

    /** @param policyVersion phiên bản văn bản đồng ý xử lý dữ liệu đang áp dụng */
    public record Info(String name, String address, String hotline, String email,
                       String bankBin, String bankAccount, String bankHolder, String policyVersion) { }

    public record Hours(LocalTime open, LocalTime close) { }

    /** @param noShowLimit số lần vắng trong 90 ngày khiến lịch phải chờ duyệt */
    public record Rules(boolean autoConfirm, int minLeadHours, int maxAheadDays, int maxUpcoming, int confirmHours, int noShowLimit,
                        int cancelHours, int maxReschedules, int walkInLimit, int lateGraceMinutes, int earlyCheckInMinutes,
                        int maxCalls, int maxProfiles) { }

    public static ClinicSettings defaults() {
        Map<DayOfWeek, Hours> week = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.SUNDAY) week.put(day, new Hours(LocalTime.of(7, 30), LocalTime.of(20, 0)));
        }
        return new ClinicSettings(
            new Info("Phòng khám tư nhân", "128 Nguyễn Tri Phương, TP. Hồ Chí Minh", "02855500126", "lienhe@phongkham.example",
                "970436", "1012345678", "PHONG KHAM TU NHAN", "2026-01"),
            week, new Rules(true, 2, 30, 3, 2, 2, 2, 2, 4, 15, 60, 3, 10));
    }

    public void check() {
        Checks c = new Checks().text(info.name(), "info.name", "Tên phòng khám", 100)
            .text(info.address(), "info.address", "Địa chỉ", 200)
            .text(info.hotline(), "info.hotline", "Hotline", 20)
            .that(Text.email(info.email()) != null, "info.email", "Email không hợp lệ.")
            .that(info.bankBin() != null && info.bankBin().matches("\\d{6}"), "info.bankBin", "Mã ngân hàng gồm 6 chữ số.")
            .that(info.bankAccount() != null && info.bankAccount().matches("[0-9A-Za-z]{4,19}"), "info.bankAccount", "Số tài khoản từ 4 đến 19 ký tự.")
            .text(info.bankHolder(), "info.bankHolder", "Chủ tài khoản", 50)
            .text(info.policyVersion(), "info.policyVersion", "Phiên bản văn bản đồng ý", 20)
            .that(!openingHours.isEmpty(), "openingHours", "Phải mở cửa ít nhất một ngày trong tuần.");
        openingHours.forEach((day, h) -> c.that(h.open() != null && h.close() != null && h.open().isBefore(h.close()),
            "openingHours." + day, "Giờ mở cửa phải trước giờ đóng cửa."));
        range(c, rules.minLeadHours(), 0, 72, "minLeadHours");
        range(c, rules.maxAheadDays(), 1, 180, "maxAheadDays");
        range(c, rules.maxUpcoming(), 1, 20, "maxUpcoming");
        range(c, rules.confirmHours(), 1, 24, "confirmHours");
        range(c, rules.noShowLimit(), 1, 20, "noShowLimit");
        range(c, rules.cancelHours(), 0, 72, "cancelHours");
        range(c, rules.maxReschedules(), 0, 10, "maxReschedules");
        range(c, rules.walkInLimit(), 0, 30, "walkInLimit");
        range(c, rules.lateGraceMinutes(), 0, 120, "lateGraceMinutes");
        range(c, rules.earlyCheckInMinutes(), 0, 240, "earlyCheckInMinutes");
        range(c, rules.maxCalls(), 1, 10, "maxCalls");
        range(c, rules.maxProfiles(), 1, 50, "maxProfiles");
        c.done();
    }

    private static void range(Checks c, int value, int min, int max, String field) {
        c.that(value >= min && value <= max, "rules." + field, "Giá trị phải từ " + min + " đến " + max + ".");
    }
}
