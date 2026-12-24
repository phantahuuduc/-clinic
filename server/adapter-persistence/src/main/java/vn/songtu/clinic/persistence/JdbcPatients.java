package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.patient.Patient;
import vn.songtu.clinic.application.patient.in.PatientViews.Allergy;
import vn.songtu.clinic.application.patient.out.PatientStore;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;

public final class JdbcPatients implements PatientStore {

    private final Db db;

    public JdbcPatients(Db db) { this.db = db; }

    @Override
    public void insert(Patient p, Instant now) {
        db.insert("patients", "id", p.id(), "owner_user_id", p.ownerUserId(), "code", p.code(), "relation", p.relation(), "full_name", p.fullName(),
            "search_name", Text.searchable(p.fullName()), "dob", p.dob(), "gender", p.gender(), "phone", p.phone(), "identity_enc", p.identityEnc(),
            "identity_last4", p.identityLast4(), "address", p.address(), "guardian_name", p.guardianName(), "allergy_status", p.allergyStatus(),
            "chronic_notes", p.chronicNotes(), "consent_status", p.consentStatus(), "created_at", now);
    }

    @Override
    public void update(Patient p) {
        db.sql("""
                UPDATE patients SET full_name = :name, search_name = :search, dob = :dob, gender = :gender, phone = :phone, identity_enc = :enc,
                       identity_last4 = :last4, address = :address, guardian_name = :guardian, allergy_status = :allergy, chronic_notes = :notes,
                       consent_status = :consent
                 WHERE id = :id""")
            .p("name", p.fullName()).p("search", Text.searchable(p.fullName())).p("dob", p.dob()).p("gender", p.gender()).p("phone", p.phone())
            .p("enc", p.identityEnc()).p("last4", p.identityLast4()).p("address", p.address()).p("guardian", p.guardianName())
            .p("allergy", p.allergyStatus()).p("notes", p.chronicNotes()).p("consent", p.consentStatus()).p("id", p.id()).update();
    }

    @Override
    public Optional<Patient> find(String id) { return db.sql("SELECT * FROM patients WHERE id = :id").p("id", id).one(Patient.class); }

    @Override
    public Optional<Patient> lock(String id) { return db.sql("SELECT * FROM patients WHERE id = :id FOR UPDATE").p("id", id).one(Patient.class); }

    @Override
    public List<Patient> ownedBy(String userId) {
        return db.sql("SELECT * FROM patients WHERE owner_user_id = :u AND hidden_at IS NULL ORDER BY (relation = 'SELF') DESC, id").p("u", userId).list(Patient.class);
    }

    @Override
    public List<Patient> search(String phone, String code, String name, int limit) {
        return db.sql("SELECT * FROM patients WHERE hidden_at IS NULL AND (phone = :phone OR code = :code OR search_name LIKE :name) ORDER BY search_name, dob LIMIT :n")
            .p("phone", phone).p("code", code).p("name", "%" + name.replaceAll("[%_\\\\]", "") + "%").p("n", limit).list(Patient.class);
    }

    @Override
    public boolean duplicateExists(String owner, String name, LocalDate dob, String phone) {
        return db.sql("SELECT 1 FROM patients WHERE hidden_at IS NULL AND search_name = :name AND dob = :dob AND phone <=> :phone AND (:owner IS NULL OR owner_user_id = :owner) LIMIT 1")
            .p("name", name).p("dob", dob).p("phone", phone).p("owner", owner).exists();
    }

    @Override
    public boolean assignOwner(String id, String userId) {
        return db.sql("UPDATE patients SET owner_user_id = :u, relation = 'OTHER' WHERE id = :id AND owner_user_id IS NULL").p("u", userId).p("id", id).update() == 1;
    }

    @Override
    public void hide(String id, Instant at) { db.sql("UPDATE patients SET hidden_at = :at WHERE id = :id").p("at", at).p("id", id).update(); }

    @Override
    public List<Allergy> allergies(String id) {
        return db.sql("SELECT label, reaction FROM patient_allergies WHERE patient_id = :id ORDER BY label").p("id", id).list(Allergy.class);
    }

    @Override
    public void replaceAllergies(String id, List<Allergy> allergies, String by) {
        db.sql("DELETE FROM patient_allergies WHERE patient_id = :id").p("id", id).update();
        for (Allergy a : allergies) {
            db.insert("patient_allergies", "id", Ids.next(), "patient_id", id, "label", a.label(), "label_search", Text.searchable(a.label()),
                "reaction", a.reaction(), "recorded_by", by);
        }
    }

    @Override
    public void addConsent(String patientId, String version, String action, boolean childAsked, String actorId, String ip, Instant at) {
        db.insert("consents", "id", Ids.next(), "patient_id", patientId, "policy_version", version, "action", action, "child_asked", childAsked,
            "actor_id", actorId, "ip", ip, "at", at);
    }
}
