package vn.songtu.clinic.application.patient.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.patient.Patient;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;

public interface PatientStore {

    void insert(Patient patient, Instant now);

    /** Ghi lại mọi cột đổi được, trừ chủ sở hữu. */
    void update(Patient patient);

    Optional<Patient> find(String id);

    /** Khóa dòng tới hết giao dịch; dùng để tuần tự hóa thao tác trên cùng một hồ sơ. */
    Optional<Patient> lock(String id);

    /** Hồ sơ chưa ẩn của một tài khoản. */
    List<Patient> ownedBy(String userId);

    List<Patient> search(String phone, String code, String searchName, int limit);

    boolean duplicateExists(String ownerUserId, String searchName, LocalDate dob, String phone);

    /** Trả về false nếu hồ sơ đã có chủ. */
    boolean assignOwner(String patientId, String userId);

    void hide(String id, Instant at);

    List<Allergy> allergies(String patientId);

    void replaceAllergies(String patientId, List<Allergy> allergies, String recordedBy);

    void addConsent(String patientId, String policyVersion, String action, boolean childAsked, String actorId, String ip, Instant at);
}
