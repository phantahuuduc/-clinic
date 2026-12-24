package vn.songtu.clinic.domain.patient;

import java.time.LocalDate;
import java.time.Period;

/** Các mốc tuổi ảnh hưởng tới đồng ý dữ liệu, ưu tiên và đơn thuốc. */
public final class AgeRules {

    private AgeRules() { }

    public static int years(LocalDate dob, LocalDate on) { return Period.between(dob, on).getYears(); }

    public static int months(LocalDate dob, LocalDate on) { return (int) Period.between(dob, on).toTotalMonths(); }

    /** QT-01: dưới 18 tuổi phải có người giám hộ. */
    public static boolean needsGuardian(LocalDate dob, LocalDate on) { return years(dob, on) < 18; }

    /** QT-01: từ 7 tuổi đến dưới 18 phải xác nhận đã hỏi ý kiến trẻ. */
    public static boolean needsChildAssent(LocalDate dob, LocalDate on) { return needsGuardian(dob, on) && years(dob, on) >= 7; }

    /** Đơn thuốc cho trẻ dưới 72 tháng phải có cân nặng và người đưa khám (KB-05). */
    public static boolean needsWeight(LocalDate dob, LocalDate on) { return months(dob, on) < 72; }

    public static String label(LocalDate dob, LocalDate on) {
        return needsWeight(dob, on) ? months(dob, on) + " tháng" : years(dob, on) + " tuổi";
    }
}
