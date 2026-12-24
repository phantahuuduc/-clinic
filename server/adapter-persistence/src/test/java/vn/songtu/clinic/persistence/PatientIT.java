package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static vn.songtu.clinic.persistence.World.refused;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.patient.in.PatientUseCases.AddProfile;
import vn.songtu.clinic.application.patient.in.PatientUseCases.DeskPatient;
import vn.songtu.clinic.application.patient.in.PatientUseCases.MedicalNotes;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.patient.ConsentStatus;
import vn.songtu.clinic.domain.patient.Gender;
import vn.songtu.clinic.domain.patient.PatientForm;
import vn.songtu.clinic.domain.patient.Relation;

class PatientIT {

    private World w;
    private Actor ha;

    @BeforeEach
    void start() {
        w = new World();
        ha = w.patient("Nguyễn Thu Hà", "0905550118");
    }

    private static PatientForm child(String name, int years) {
        return new PatientForm(name, World.MONDAY.minusYears(years), Gender.MALE, null, null, null, "Nguyễn Thu Hà");
    }

    private static AddProfile add(PatientForm form, boolean asked) { return new AddProfile(form, Relation.CHILD, true, asked, false); }

    @Test
    @DisplayName("HS-01, QT-01: thêm con; trẻ từ 7 tuổi phải được hỏi ý kiến")
    void addChild() {
        w.patients.add(ha, add(child("Trần Gia Bảo", 5), false));
        refused("INVALID", () -> w.patients.add(ha, add(child("Trần Gia An", 7), false)));
        w.patients.add(ha, add(child("Trần Gia An", 7), true));
        assertEquals(3, w.patients.mine(ha).size());
        assertEquals(1, w.count("SELECT COUNT(*) FROM consents WHERE child_asked"));
    }

    @Test
    @DisplayName("QT-02: tối đa 10 hồ sơ; trùng thì cảnh báo nhưng vẫn thêm được khi xác nhận")
    void limitAndDuplicate() {
        var form = child("Trần Gia Bảo", 5);
        w.patients.add(ha, add(form, false));
        refused("DUPLICATE_PROFILE", () -> w.patients.add(ha, add(new PatientForm("tran gia  bao", form.dob(), Gender.MALE, null, null, null, "Hà"), false)));
        w.patients.add(ha, new AddProfile(form, Relation.CHILD, true, false, true));
        for (int i = 0; i < 7; i++) w.patients.add(ha, add(child("Bé " + (char) ('A' + i), 3), false));
        refused("PROFILE_LIMIT", () -> w.patients.add(ha, add(child("Bé Z", 3), false)));
    }

    @Test
    @DisplayName("TK-04: hồ sơ của người khác trả về như không tồn tại; sai vai trò bị từ chối")
    void ownership() {
        Actor other = w.patient("Lê Minh", "0905550119");
        String mine = w.selfProfile(ha);
        refused("NOT_FOUND", () -> w.patients.update(other, mine, child("X", 40)));
        refused("NOT_FOUND", () -> w.patients.hide(other, mine));
        refused("FORBIDDEN", () -> w.patients.mine(w.user(Role.DOCTOR, "BS")));
        refused("FORBIDDEN", () -> w.patients.search(ha, "0905550118"));
    }

    @Test
    @DisplayName("HS-02: phân biệt chưa khai thác, không dị ứng và có dị ứng")
    void allergies() {
        String id = w.selfProfile(ha);
        assertEquals(AllergyStatus.UNKNOWN, w.patients.mine(ha).getFirst().allergyStatus());
        refused("INVALID", () -> w.patients.updateMedical(ha, id, new MedicalNotes(AllergyStatus.HAS, List.of(), null)));
        refused("INVALID", () -> w.patients.updateMedical(ha, id, new MedicalNotes(AllergyStatus.NONE, List.of(new Allergy("Amoxicillin", null)), null)));
        refused("INVALID", () -> w.patients.updateMedical(ha, id, new MedicalNotes(AllergyStatus.HAS, List.of(new Allergy("Tôm", null), new Allergy("tom", null)), null)));
        var p = w.patients.updateMedical(ha, id, new MedicalNotes(AllergyStatus.HAS, List.of(new Allergy("Amoxicillin", "Nổi mẩn")), "Hen"));
        assertEquals(List.of(new Allergy("Amoxicillin", "Nổi mẩn")), p.allergies());
        assertEquals(0, w.count("SELECT COUNT(*) FROM audit_logs WHERE detail LIKE '%moxi%'"), "nhật ký không chứa tên chất dị ứng");
    }

    @Test
    @DisplayName("Số định danh được mã hóa khi lưu và chỉ hiện 4 số cuối")
    void identityIsProtected() {
        String id = w.selfProfile(ha);
        var form = new PatientForm("Nguyễn Thu Hà", World.MONDAY.minusYears(30), Gender.FEMALE, "0905550118", "079190001234", "12 Lê Lợi", null);
        assertEquals("1234", w.patients.update(ha, id, form).identityLast4());
        assertEquals(0, w.count("SELECT COUNT(*) FROM patients WHERE identity_enc = '079190001234'"));
        var unchanged = new PatientForm("Nguyễn Thu Hà", form.dob(), Gender.FEMALE, "0905550118", null, "34 Lê Lợi", null);
        assertEquals("1234", w.patients.update(ha, id, unchanged).identityLast4(), "để trống nghĩa là giữ số cũ");
        assertEquals(0, w.count("SELECT COUNT(*) FROM audit_logs WHERE detail LIKE '%079190001234%'"));
    }

    @Test
    @DisplayName("QT-01b: rút đồng ý rồi cấp lại, cả hai lần đều để lại bằng chứng")
    void consentWithdrawal() {
        String id = w.selfProfile(ha);
        assertEquals(ConsentStatus.WITHDRAWN, w.patients.changeConsent(ha, id, false).consentStatus());
        assertEquals(ConsentStatus.GRANTED, w.patients.changeConsent(ha, id, true).consentStatus());
        assertEquals(3, w.count("SELECT COUNT(*) FROM consents"));
        assertThrows(org.springframework.dao.DataAccessException.class, () -> w.db.sql("DELETE FROM consents").update());
    }

    @Test
    @DisplayName("QT-02, HS-04: hồ sơ tạo tại quầy chỉ nối vào tài khoản bằng mã do khách tạo")
    void linkWalkInProfile() {
        Actor desk = w.user(Role.RECEPTIONIST, "Lễ tân");
        var walkIn = w.patients.register(desk, new DeskPatient(new PatientForm("Nguyễn Thu Hà", World.MONDAY.minusYears(36), Gender.FEMALE, "0905550118", null, null, null), true, false, false));
        assertFalse(walkIn.linked());
        assertEquals(1, w.patients.mine(ha).size(), "trùng số điện thoại không tự nối");
        refused("CODE_INVALID", () -> w.patients.link(desk, walkIn.id(), "000000"));

        String expired = w.patients.createLinkCode(ha).code();
        w.clock.plus(Duration.ofMinutes(10));
        refused("CODE_INVALID", () -> w.patients.link(desk, walkIn.id(), expired));

        String code = w.patients.createLinkCode(ha).code();
        assertTrue(w.patients.link(desk, walkIn.id(), code).linked());
        assertEquals(2, w.patients.mine(ha).size());
        refused("ALREADY_LINKED", () -> w.patients.link(desk, walkIn.id(), code));
    }

    @Test
    @DisplayName("TD-01: lễ tân tìm theo số điện thoại, mã hồ sơ hoặc tên không dấu, không thấy tên chất dị ứng")
    void deskSearch() {
        Actor desk = w.user(Role.RECEPTIONIST, "Lễ tân");
        assertEquals(1, w.patients.search(desk, "+84905550118").size());
        assertEquals(1, w.patients.search(desk, "bn000001").size());
        assertEquals(1, w.patients.search(desk, "thu ha").size());
        assertEquals(0, w.patients.search(desk, "%%%").stream().filter(p -> p.fullName().contains("%")).count());
        refused("QUERY_TOO_SHORT", () -> w.patients.search(desk, "ha"));
    }

    @Test
    void hideProfile() {
        var child = w.patients.add(ha, add(child("Trần Gia Bảo", 5), false));
        w.patients.hide(ha, child.id());
        assertEquals(1, w.patients.mine(ha).size());
        refused("SELF_PROFILE", () -> w.patients.hide(ha, w.selfProfile(ha)));
    }
}
