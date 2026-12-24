package vn.songtu.clinic.domain.reception;

import java.time.LocalDate;
import vn.songtu.clinic.domain.patient.AgeRules;

/** QT-13: chỉ năm lý do này được ưu tiên. Lý do theo tuổi được đối chiếu với ngày sinh. */
public enum PriorityReason {

    EMERGENCY, UNDER_6, PREGNANT, SEVERE_DISABILITY, OVER_75;

    public boolean fits(LocalDate dob, LocalDate today) {
        return switch (this) {
            case UNDER_6 -> AgeRules.years(dob, today) < 6;
            case OVER_75 -> AgeRules.years(dob, today) >= 75;
            default -> true;
        };
    }
}
