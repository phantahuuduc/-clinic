package vn.songtu.clinic.application.patient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.identity.OneTimeCodes;
import vn.songtu.clinic.application.identity.OneTimeCodes.Purpose;
import vn.songtu.clinic.application.patient.in.PatientUseCases;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;
import vn.songtu.clinic.application.patient.in.PatientViews.DeskProfile;
import vn.songtu.clinic.application.patient.in.PatientViews.Profile;
import vn.songtu.clinic.application.patient.out.FieldCipher;
import vn.songtu.clinic.application.patient.out.PatientActivity;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.Counters;
import vn.songtu.clinic.application.shared.out.UnitOfWork;
import vn.songtu.clinic.domain.patient.AgeRules;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.patient.ConsentStatus;
import vn.songtu.clinic.domain.patient.PatientForm;
import vn.songtu.clinic.domain.patient.Relation;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

public final class PatientService implements PatientUseCases {

    static final Duration LINK_CODE_TTL = Duration.ofMinutes(10);

    private final PatientStore patients;
    private final PatientActivity activity;
    private final FieldCipher cipher;
    private final SettingsStore settings;
    private final OneTimeCodes codes;
    private final Counters counters;
    private final AuditTrail audit;
    private final UnitOfWork tx;
    private final Clock clock;

    public PatientService(PatientStore patients, PatientActivity activity, FieldCipher cipher, SettingsStore settings, OneTimeCodes codes,
                          Counters counters, AuditTrail audit, UnitOfWork tx, Clock clock) {
        this.patients = patients;
        this.activity = activity;
        this.cipher = cipher;
        this.settings = settings;
        this.codes = codes;
        this.counters = counters;
        this.audit = audit;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public List<Profile> mine(Actor actor) {
        return patients.ownedBy(actor.must(Role.PATIENT).userId()).stream().map(this::profile).toList();
    }

    @Override
    public Profile add(Actor actor, AddProfile command) {
        actor.must(Role.PATIENT);
        PatientForm form = checked(command.form(), false);
        new Checks().that(command.relation() != null && command.relation() != Relation.SELF, "relation", "Chọn quan hệ với bạn.").done();
        requireConsent(form.dob(), command.consent(), command.childAsked());
        return tx.call(() -> {
            int limit = settings.load().rules().maxProfiles();
            if (patients.ownedBy(actor.userId()).size() >= limit) {
                throw BusinessException.conflict("PROFILE_LIMIT", "Mỗi tài khoản có tối đa " + limit + " hồ sơ.");
            }
            warnDuplicate(actor.userId(), form, command.acceptDuplicate());
            return profile(create(actor, actor.userId(), command.relation(), form, command.childAsked()));
        });
    }

    @Override
    public Profile update(Actor actor, String patientId, PatientForm raw) {
        return tx.call(() -> {
            Patient old = own(actor, patientId);
            PatientForm form = checked(raw, old.relation() == Relation.SELF);
            Patient updated = apply(old, form);
            patients.update(updated);
            auditChange(actor, old, updated);
            return profile(updated);
        });
    }

    @Override
    public Profile updateMedical(Actor actor, String patientId, MedicalNotes notes) {
        return tx.call(() -> {
            Patient old = own(actor, patientId);
            saveMedical(actor, old, notes);
            return profile(patients.find(patientId).orElseThrow());
        });
    }

    /** Dùng chung cho chủ hồ sơ và bác sĩ đang khám; bên gọi chịu trách nhiệm kiểm tra quyền. */
    public void saveMedical(Actor actor, Patient old, MedicalNotes notes) {
        List<Allergy> allergies = notes.allergies() == null ? List.of() : notes.allergies().stream()
            .map(a -> new Allergy(Text.clean(a.label()), Text.cleanOrNull(a.reaction()))).toList();
        Checks c = new Checks().that(notes.allergyStatus() != null, "allergyStatus", "Chọn tình trạng dị ứng.")
            .that(notes.allergyStatus() != AllergyStatus.HAS || !allergies.isEmpty(), "allergies", "Nhập ít nhất một chất gây dị ứng.")
            .that(notes.allergyStatus() == AllergyStatus.HAS || allergies.isEmpty(), "allergies", "Đã nhập chất dị ứng thì phải chọn “Có dị ứng”.")
            .that(allergies.size() <= 30, "allergies", "Tối đa 30 chất.")
            .optional(notes.chronicNotes(), "chronicNotes", "Bệnh nền", 500);
        allergies.forEach(a -> c.text(a.label(), "allergies", "Tên chất gây dị ứng", 100).optional(a.reaction(), "allergies", "Biểu hiện", 200));
        c.that(allergies.stream().map(a -> Text.searchable(a.label())).distinct().count() == allergies.size(), "allergies", "Có chất bị nhập hai lần.");
        c.done();
        patients.replaceAllergies(old.id(), allergies, actor.userId());
        patients.update(new Patient(old.id(), old.ownerUserId(), old.code(), old.relation(), old.fullName(), old.dob(), old.gender(), old.phone(),
            old.identityEnc(), old.identityLast4(), old.address(), old.guardianName(), notes.allergyStatus(), Text.cleanOrNull(notes.chronicNotes()),
            old.consentStatus(), old.hiddenAt()));
        audit.record(actor, "PATIENT_MEDICAL_UPDATED", "patient", old.id(), Map.of("allergyStatus", notes.allergyStatus(), "count", allergies.size()));
    }

    @Override
    public void hide(Actor actor, String patientId) {
        tx.run(() -> {
            Patient p = own(actor, patientId);
            if (p.relation() == Relation.SELF) throw BusinessException.conflict("SELF_PROFILE", "Không ẩn được hồ sơ của chính bạn.");
            if (activity.hasUpcoming(patientId)) {
                throw BusinessException.conflict("HAS_APPOINTMENTS", "Hồ sơ còn lịch hẹn sắp tới. Hủy lịch trước rồi ẩn hồ sơ.");
            }
            patients.hide(patientId, clock.instant());
            audit.record(actor, "PATIENT_HIDDEN", "patient", patientId, Map.of());
        });
    }

    @Override
    public Profile changeConsent(Actor actor, String patientId, boolean granted) {
        return tx.call(() -> {
            Patient p = own(actor, patientId);
            ConsentStatus next = granted ? ConsentStatus.GRANTED : ConsentStatus.WITHDRAWN;
            if (p.consentStatus() == next) return profile(p);
            if (!granted && activity.hasUpcoming(patientId)) {
                throw BusinessException.conflict("HAS_APPOINTMENTS", "Hồ sơ còn lịch hẹn sắp tới. Hủy lịch trước rồi rút đồng ý.");
            }
            Patient updated = new Patient(p.id(), p.ownerUserId(), p.code(), p.relation(), p.fullName(), p.dob(), p.gender(), p.phone(), p.identityEnc(),
                p.identityLast4(), p.address(), p.guardianName(), p.allergyStatus(), p.chronicNotes(), next, p.hiddenAt());
            patients.update(updated);
            patients.addConsent(p.id(), policy(), granted ? "GRANT" : "WITHDRAW", false, actor.userId(), actor.ip(), clock.instant());
            return profile(updated);
        });
    }

    @Override
    public LinkCode createLinkCode(Actor actor) {
        actor.must(Role.PATIENT);
        Instant expires = clock.instant().plus(LINK_CODE_TTL);
        return new LinkCode(tx.call(() -> codes.issueUnique(Purpose.LINK_PROFILE, actor.userId(), expires)), expires);
    }

    @Override
    public List<DeskProfile> search(Actor actor, String query) {
        actor.must(Role.RECEPTIONIST, Role.ADMIN);
        String q = Text.clean(query);
        if (q == null || q.length() < 3) throw BusinessException.invalid("QUERY_TOO_SHORT", "Nhập ít nhất 3 ký tự.");
        return patients.search(Text.phone(q), q.toUpperCase(), Text.searchable(q), 20).stream().map(this::deskProfile).toList();
    }

    @Override
    public DeskProfile register(Actor actor, DeskPatient command) {
        actor.must(Role.RECEPTIONIST);
        PatientForm form = checked(command.form(), true);
        requireConsent(form.dob(), command.consent(), command.childAsked());
        return tx.call(() -> {
            warnDuplicate(null, form, command.acceptDuplicate());
            return deskProfile(create(actor, null, null, form, command.childAsked()));
        });
    }

    @Override
    public DeskProfile updateAtDesk(Actor actor, String patientId, PatientForm raw) {
        actor.must(Role.RECEPTIONIST);
        return tx.call(() -> {
            Patient old = patients.lock(patientId).orElseThrow(() -> BusinessException.notFound("hồ sơ"));
            Patient updated = apply(old, checked(raw, false));
            patients.update(updated);
            auditChange(actor, old, updated);
            return deskProfile(updated);
        });
    }

    /** QT-02: chỉ nối khi khách có mặt, lễ tân đã xem giấy tờ và nhập mã do chính khách tạo. */
    @Override
    public DeskProfile link(Actor actor, String patientId, String code) {
        actor.must(Role.RECEPTIONIST);
        Patient p = patients.find(patientId).orElseThrow(() -> BusinessException.notFound("hồ sơ"));
        if (p.ownerUserId() != null) throw BusinessException.conflict("ALREADY_LINKED", "Hồ sơ này đã thuộc một tài khoản.");
        String userId = codes.consumeByCode(Purpose.LINK_PROFILE, code, actor.userId());
        return tx.call(() -> {
            int limit = settings.load().rules().maxProfiles();
            if (patients.ownedBy(userId).size() >= limit) throw BusinessException.conflict("PROFILE_LIMIT", "Tài khoản này đã đủ " + limit + " hồ sơ.");
            if (!patients.assignOwner(patientId, userId)) throw BusinessException.conflict("ALREADY_LINKED", "Hồ sơ này đã thuộc một tài khoản.");
            audit.record(actor, "PATIENT_LINKED", "patient", patientId, Map.of("userId", userId));
            return deskProfile(patients.find(patientId).orElseThrow());
        });
    }

    /** Lễ tân điền thêm chỗ còn trống khi tiếp đón; không ghi đè thông tin đã có. */
    public void fillBlanks(Actor actor, Patient p, String identityNo, String address) {
        String id = p.identityEnc() == null ? Text.cleanOrNull(identityNo) : null;
        String home = p.address() == null ? Text.cleanOrNull(address) : p.address();
        if (id == null && java.util.Objects.equals(home, p.address())) return;
        PatientForm form = new PatientForm(p.fullName(), p.dob(), p.gender(), p.phone(), id, home, p.guardianName());
        form.check(today(), false);
        Patient updated = apply(p, form);
        patients.update(updated);
        auditChange(actor, p, updated);
    }

    /** Tạo hồ sơ “Bản thân” khi đăng ký xong. Gọi trong giao dịch của bên đăng ký. */
    public Patient createSelf(Actor actor, PatientForm form) { return create(actor, actor.userId(), Relation.SELF, form, false); }

    public DeskProfile deskProfile(Patient p) {
        return new DeskProfile(p.id(), p.code(), p.fullName(), p.dob(), AgeRules.label(p.dob(), today()), p.gender(), p.phone(), p.identityLast4(),
            p.address(), p.guardianName(), p.allergyStatus(), p.consentStatus(), p.ownerUserId() != null);
    }

    public Profile profile(Patient p) {
        return new Profile(p.id(), p.code(), p.relation(), p.fullName(), p.dob(), AgeRules.label(p.dob(), today()), p.gender(), p.phone(), p.identityLast4(),
            p.address(), p.guardianName(), p.allergyStatus(), patients.allergies(p.id()), p.chronicNotes(), p.consentStatus());
    }

    private Patient own(Actor actor, String patientId) {
        actor.must(Role.PATIENT);
        return patients.lock(patientId).filter(p -> actor.userId().equals(p.ownerUserId()) && p.hiddenAt() == null)
            .orElseThrow(() -> BusinessException.notFound("hồ sơ"));
    }

    private Patient create(Actor actor, String owner, Relation relation, PatientForm form, boolean childAsked) {
        Patient p = apply(new Patient(Ids.next(), owner, String.format("BN%06d", counters.next("patient")), relation, null, null, null, null, null, null,
            null, null, AllergyStatus.UNKNOWN, null, ConsentStatus.GRANTED, null), form);
        patients.insert(p, clock.instant());
        patients.addConsent(p.id(), policy(), "GRANT", childAsked, actor.userId(), actor.ip(), clock.instant());
        audit.record(actor, "PATIENT_CREATED", "patient", p.id(), Map.of("code", p.code()));
        return p;
    }

    private Patient apply(Patient old, PatientForm f) {
        String id = f.identityNo();
        return new Patient(old.id(), old.ownerUserId(), old.code(), old.relation(), f.fullName(), f.dob(), f.gender(), f.phone(),
            id == null ? old.identityEnc() : cipher.encrypt(id), id == null ? old.identityLast4() : id.substring(id.length() - 4),
            f.address(), f.guardianName(), old.allergyStatus(), old.chronicNotes(), old.consentStatus(), old.hiddenAt());
    }

    private PatientForm checked(PatientForm raw, boolean phoneRequired) {
        if (raw == null) throw BusinessException.invalid("INVALID", "Thiếu thông tin hồ sơ.");
        PatientForm form = raw.normalised();
        form.check(today(), phoneRequired);
        return form;
    }

    private void requireConsent(LocalDate dob, boolean consent, boolean childAsked) {
        new Checks().that(consent, "consent", "Cần đồng ý xử lý dữ liệu sức khỏe để tạo hồ sơ.")
            .that(childAsked || !AgeRules.needsChildAssent(dob, today()), "childAsked", "Trẻ từ 7 tuổi cần được hỏi ý kiến.").done();
    }

    private void warnDuplicate(String owner, PatientForm f, boolean accepted) {
        if (!accepted && patients.duplicateExists(owner, Text.searchable(f.fullName()), f.dob(), f.phone())) {
            throw BusinessException.conflict("DUPLICATE_PROFILE", "Đã có hồ sơ trùng họ tên, ngày sinh và số điện thoại.");
        }
    }

    /** Nhật ký chỉ ghi tên các trường đã đổi, không ghi giá trị để khỏi nhân bản dữ liệu cá nhân. */
    private void auditChange(Actor actor, Patient a, Patient b) {
        Map<String, Boolean> changed = new LinkedHashMap<>();
        changed.put("fullName", !a.fullName().equals(b.fullName()));
        changed.put("dob", !a.dob().equals(b.dob()));
        changed.put("phone", !java.util.Objects.equals(a.phone(), b.phone()));
        changed.put("identityNo", !java.util.Objects.equals(a.identityEnc(), b.identityEnc()));
        changed.put("address", !java.util.Objects.equals(a.address(), b.address()));
        List<String> fields = changed.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList();
        if (!fields.isEmpty()) audit.record(actor, "PATIENT_UPDATED", "patient", b.id(), Map.of("fields", fields));
    }

    private String policy() { return settings.load().info().policyVersion(); }

    private LocalDate today() { return VnTime.date(clock.instant()); }
}
