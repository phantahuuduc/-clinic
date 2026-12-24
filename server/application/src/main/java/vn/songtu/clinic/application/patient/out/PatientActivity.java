package vn.songtu.clinic.application.patient.out;

/** Điều hồ sơ cần biết từ bối cảnh lịch hẹn. */
public interface PatientActivity {

    boolean hasUpcoming(String patientId);
}
