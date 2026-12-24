package vn.songtu.clinic.application.patient.in;

import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.patient.ConsentStatus;
import vn.songtu.clinic.domain.patient.Gender;
import vn.songtu.clinic.domain.patient.Relation;

public final class PatientViews {

    private PatientViews() { }

    public record Allergy(String label, String reaction) { }

    /** Dạng chủ tài khoản thấy. Số định danh chỉ hiện 4 số cuối. */
    public record Profile(String id, String code, Relation relation, String fullName, LocalDate dob, String age, Gender gender,
                          String phone, String identityLast4, String address, String guardianName, AllergyStatus allergyStatus,
                          List<Allergy> allergies, String chronicNotes, ConsentStatus consentStatus) { }

    /** Dạng lễ tân thấy: phần hành chính và cờ dị ứng, không có tên hoạt chất hay bệnh nền (SRS mục 2). */
    public record DeskProfile(String id, String code, String fullName, LocalDate dob, String age, Gender gender, String phone,
                              String identityLast4, String address, String guardianName, AllergyStatus allergyStatus,
                              ConsentStatus consentStatus, boolean linked) { }
}
