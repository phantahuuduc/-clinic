package vn.songtu.clinic.domain.patient;

import java.time.LocalDate;
import java.util.regex.Pattern;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Text;

/** Phần hành chính của hồ sơ, đã làm sạch. {@code identityNo} null nghĩa là không đổi. */
public record PatientForm(String fullName, LocalDate dob, Gender gender, String phone, String identityNo,
                          String address, String guardianName) {

    private static final Pattern IDENTITY = Pattern.compile("\\d{12}");
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{M} '.-]+");

    public PatientForm normalised() {
        return new PatientForm(Text.clean(fullName), dob, gender, Text.cleanOrNull(phone) == null ? null : Text.phone(phone) == null ? phone : Text.phone(phone),
            Text.cleanOrNull(identityNo), Text.cleanOrNull(address), Text.cleanOrNull(guardianName));
    }

    public void check(LocalDate today, boolean phoneRequired) {
        Checks c = new Checks().text(fullName, "fullName", "Họ tên", 100)
            .that(fullName == null || fullName.isBlank() || NAME.matcher(fullName).matches(), "fullName", "Họ tên chỉ gồm chữ cái.")
            .that(dob != null && !dob.isAfter(today) && dob.isAfter(today.minusYears(120)), "dob", "Ngày sinh không hợp lệ.")
            .that(gender != null, "gender", "Chọn giới tính.")
            .that(phone == null ? !phoneRequired : Text.phone(phone) != null, "phone", "Số điện thoại gồm 10 số, bắt đầu bằng 0.")
            .that(identityNo == null || IDENTITY.matcher(identityNo).matches(), "identityNo", "Số định danh gồm 12 chữ số.")
            .optional(address, "address", "Địa chỉ", 200)
            .optional(guardianName, "guardianName", "Người giám hộ", 100);
        if (dob != null && AgeRules.needsGuardian(dob, today)) {
            c.text(guardianName, "guardianName", "Người giám hộ của trẻ dưới 18 tuổi", 100);
        }
        c.done();
    }
}
