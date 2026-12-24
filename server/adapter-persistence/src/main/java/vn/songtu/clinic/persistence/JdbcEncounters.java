package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.booking.out.FollowUpLinks;
import vn.songtu.clinic.application.clinical.in.ClinicalViews.*;
import vn.songtu.clinic.application.clinical.out.EncounterStore;
import vn.songtu.clinic.domain.clinical.DrugLine;
import vn.songtu.clinic.domain.clinical.OrderStatus;
import vn.songtu.clinic.domain.clinical.Vitals;
import vn.songtu.clinic.domain.shared.Ids;

public final class JdbcEncounters implements EncounterStore, FollowUpLinks {

    private record Row(String id, String appointmentId, String patientId, String doctorId, EncounterStatus status, int version, String vitals, String symptoms,
                       String examination, String diagnosis, String icd10, String advice, Double weightKg, String companionName, LocalDate followUpDate,
                       String followUpNote, Instant completedAt) {
        Head toHead() {
            Vitals v = vitals == null ? Vitals.NONE : JdbcShared.read(vitals, Vitals.class);
            return new Head(id, appointmentId, patientId, doctorId, status, version, new Notes(v, symptoms, examination, diagnosis, icd10, advice, followUpDate, followUpNote),
                weightKg, companionName, completedAt);
        }
    }

    private record PrescriptionRow(String id, String code, PrescriptionStatus status, String replacesId, String replaceReason, boolean longTerm, String note, Instant issuedAt) { }

    private static final String HEAD = "SELECT e.*, a.patient_id, a.doctor_id FROM encounters e JOIN appointments a ON a.id = e.appointment_id WHERE e.id = :id";

    private final Db db;

    public JdbcEncounters(Db db) { this.db = db; }

    @Override
    public void create(String id, String appointmentId, Double weightKg, String companion, Instant now) {
        db.insert("encounters", "id", id, "appointment_id", appointmentId, "weight_kg", weightKg, "companion_name", companion, "created_at", now);
    }

    @Override
    public Optional<Head> find(String id) { return db.sql(HEAD).p("id", id).one(Row.class).map(Row::toHead); }

    @Override
    public Optional<Head> lock(String id) { return db.sql(HEAD + " FOR UPDATE OF e").p("id", id).one(Row.class).map(Row::toHead); }

    @Override
    public Optional<String> idByAppointment(String id) { return db.sql("SELECT id FROM encounters WHERE appointment_id = :id").p("id", id).one(String.class); }

    @Override
    public boolean saveNotes(String id, int version, Notes n) {
        return db.sql("""
                UPDATE encounters SET version = version + 1, vitals = :v, symptoms = :s, examination = :e, diagnosis = :d, icd10 = :i, advice = :a,
                       follow_up_date = :fd, follow_up_note = :fn WHERE id = :id AND version = :ver AND status = 'DRAFT'""")
            .p("v", JdbcShared.write(n.vitals())).p("s", n.symptoms()).p("e", n.examination()).p("d", n.diagnosis()).p("i", n.icd10()).p("a", n.advice())
            .p("fd", n.followUpDate()).p("fn", n.followUpNote()).p("id", id).p("ver", version).update() == 1;
    }

    @Override
    public void saveChildDetails(String id, Double weight, String companion) {
        db.sql("UPDATE encounters SET weight_kg = :w, companion_name = :c WHERE id = :id").p("w", weight).p("c", companion).p("id", id).update();
    }

    @Override
    public boolean complete(String id, int version, Instant at) {
        return db.sql("UPDATE encounters SET status = 'COMPLETED', completed_at = :at WHERE id = :id AND version = :v AND status = 'DRAFT'")
            .p("at", at).p("id", id).p("v", version).update() == 1;
    }

    @Override
    public List<Order> orders(String id) { return db.sql("SELECT * FROM service_orders WHERE encounter_id = :id ORDER BY id").p("id", id).list(Order.class); }

    @Override
    public void addOrder(String encounterId, Order o, Instant now) {
        db.insert("service_orders", "id", o.id(), "encounter_id", encounterId, "service_id", o.serviceId(), "name", o.name(), "price", o.price(),
            "in_package", o.inPackage(), "status", o.status(), "created_at", now);
    }

    @Override
    public void setOrderStatus(String id, OrderStatus s) { db.sql("UPDATE service_orders SET status = :s WHERE id = :id").p("s", s).p("id", id).update(); }

    @Override
    public List<FileInfo> files(String id) {
        return db.sql("SELECT id, order_id, original_name AS name, mime, size, created_at FROM attachments WHERE encounter_id = :id ORDER BY id").p("id", id).list(FileInfo.class);
    }

    @Override
    public void addFile(String id, String encounterId, String orderId, String key, String name, String mime, long size, String sha, Instant now) {
        db.insert("attachments", "id", id, "encounter_id", encounterId, "order_id", orderId, "storage_key", key, "original_name", name, "mime", mime, "size", size,
            "sha256", sha, "created_at", now);
    }

    @Override
    public Optional<StoredFile> file(String id) { return db.sql("SELECT * FROM attachments WHERE id = :id").p("id", id).one(StoredFile.class); }

    @Override
    public List<Prescription> prescriptions(String encounterId) {
        return db.sql("SELECT * FROM prescriptions WHERE encounter_id = :id ORDER BY id DESC").p("id", encounterId).list(PrescriptionRow.class).stream()
            .map(r -> new Prescription(r.id(), r.code(), r.status(), r.replacesId(), r.replaceReason(), r.longTerm(), r.note(), r.issuedAt(),
                db.sql("SELECT * FROM prescription_items WHERE prescription_id = :id ORDER BY position").p("id", r.id()).list(DrugLine.class))).toList();
    }

    @Override
    public Optional<String> encounterOfPrescription(String id) { return db.sql("SELECT encounter_id FROM prescriptions WHERE id = :id").p("id", id).one(String.class); }

    @Override
    public void saveDraft(String encounterId, String id, boolean longTerm, String note, List<DrugLine> items) {
        deleteDraft(encounterId);
        db.insert("prescriptions", "id", id, "encounter_id", encounterId, "status", "DRAFT", "long_term", longTerm, "note", note);
        int position = 0;
        for (DrugLine d : items) {
            db.insert("prescription_items", "id", Ids.next(), "prescription_id", id, "position", position++, "medicine_id", d.medicineId(), "name", d.name(),
                "ingredient", d.ingredient(), "strength", d.strength(), "unit", d.unit(), "route", d.route(), "morning", d.morning(), "noon", d.noon(),
                "afternoon", d.afternoon(), "evening", d.evening(), "days", d.days(), "quantity", d.finalQuantity(), "instruction", d.instruction(), "allergy_reason", d.allergyReason());
        }
    }

    @Override
    public void deleteDraft(String encounterId) {
        db.sql("DELETE i FROM prescription_items i JOIN prescriptions p ON p.id = i.prescription_id WHERE p.encounter_id = :e AND p.status = 'DRAFT'").p("e", encounterId).update();
        db.sql("DELETE FROM prescriptions WHERE encounter_id = :e AND status = 'DRAFT'").p("e", encounterId).update();
    }

    @Override
    public void issue(String id, String code, Instant at) {
        db.sql("UPDATE prescriptions SET status = 'ISSUED', code = :c, issued_at = :at WHERE id = :id AND status = 'DRAFT'").p("c", code).p("at", at).p("id", id).update();
    }

    @Override
    public void markReplaced(String oldId, String newId, String reason) {
        db.sql("UPDATE prescriptions SET status = 'REPLACED' WHERE id = :id AND status = 'ISSUED'").p("id", oldId).update();
        db.sql("UPDATE prescriptions SET replaces_id = :old, replace_reason = :r WHERE id = :id").p("old", oldId).p("r", reason).p("id", newId).update();
    }

    @Override
    public List<Addendum> addenda(String id) {
        return db.sql("""
                SELECT x.content, x.reason, u.full_name AS doctor_name, x.at FROM encounter_addenda x JOIN doctors d ON d.id = x.doctor_id JOIN users u ON u.id = d.user_id
                 WHERE x.encounter_id = :id ORDER BY x.id""").p("id", id).list(Addendum.class);
    }

    @Override
    public void addAddendum(String encounterId, String content, String reason, String doctorId, Instant at) {
        db.insert("encounter_addenda", "id", Ids.next(), "encounter_id", encounterId, "content", content, "reason", reason, "doctor_id", doctorId, "at", at);
    }

    @Override
    public List<HistoryItem> history(String patientId) {
        return db.sql("""
                SELECT e.id AS encounter_id, a.id AS appointment_id, e.completed_at AS at, u.full_name AS doctor_name, s.name AS service_name, e.diagnosis,
                       (SELECT p.id FROM prescriptions p WHERE p.encounter_id = e.id AND p.status = 'ISSUED' LIMIT 1) AS prescription_id,
                       (SELECT COUNT(*) FROM attachments f WHERE f.encounter_id = e.id) AS file_count
                  FROM encounters e JOIN appointments a ON a.id = e.appointment_id JOIN doctors d ON d.id = a.doctor_id JOIN users u ON u.id = d.user_id
                  JOIN services s ON s.id = a.service_id WHERE a.patient_id = :p AND e.status = 'COMPLETED' ORDER BY e.completed_at DESC LIMIT 200""")
            .p("p", patientId).list(HistoryItem.class);
    }

    @Override
    public List<String> unfinished(String doctorId, Instant before) {
        return db.sql("SELECT id FROM appointments WHERE doctor_id = :d AND status = 'IN_PROGRESS' AND start_at < :b ORDER BY start_at").p("d", doctorId).p("b", before).list(String.class);
    }

    @Override
    public boolean doctorMaySee(String doctorId, String patientId, Instant dayStart, Instant dayEnd) {
        return db.sql("""
                SELECT 1 FROM appointments WHERE doctor_id = :d AND patient_id = :p AND (status IN ('IN_PROGRESS', 'COMPLETED')
                   OR (status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN') AND start_at >= :a AND start_at < :b)) LIMIT 1""")
            .p("d", doctorId).p("p", patientId).p("a", dayStart).p("b", dayEnd).exists();
    }

    @Override
    public void grant(String adminId, String patientId, String reason, Instant now, Instant until) {
        db.insert("record_access_grants", "id", Ids.next(), "admin_id", adminId, "patient_id", patientId, "reason", reason, "created_at", now, "expires_at", until);
    }

    @Override
    public boolean granted(String adminId, String patientId, Instant now) {
        return db.sql("SELECT 1 FROM record_access_grants WHERE admin_id = :a AND patient_id = :p AND expires_at > :now LIMIT 1").p("a", adminId).p("p", patientId).p("now", now).exists();
    }

    @Override
    public void addFollowUp(String encounterId, String patientId, String doctorId, String serviceId, LocalDate date, String note) {
        db.insert("follow_ups", "id", Ids.next(), "encounter_id", encounterId, "patient_id", patientId, "doctor_id", doctorId, "service_id", serviceId,
            "suggested_date", date, "note", note, "status", "SUGGESTED");
    }

    @Override
    public List<FollowUp> openFollowUps(String ownerUserId) {
        return db.sql("""
                SELECT f.id, f.patient_id, p.full_name AS patient_name, f.doctor_id, u.full_name AS doctor_name, f.service_id, s.name AS service_name, f.suggested_date, f.note
                  FROM follow_ups f JOIN patients p ON p.id = f.patient_id JOIN doctors d ON d.id = f.doctor_id JOIN users u ON u.id = d.user_id JOIN services s ON s.id = f.service_id
                 WHERE p.owner_user_id = :u AND p.hidden_at IS NULL AND f.status = 'SUGGESTED' ORDER BY f.suggested_date""").p("u", ownerUserId).list(FollowUp.class);
    }

    @Override
    public List<DueFollowUp> followUpsToRemind(LocalDate from, LocalDate until) {
        return db.sql("""
                SELECT f.* FROM follow_ups f WHERE f.status = 'SUGGESTED' AND f.suggested_date BETWEEN :from AND :until
                   AND NOT EXISTS (SELECT 1 FROM email_outbox m WHERE m.dedupe_key = CONCAT('FOLLOW_UP:', f.id)) ORDER BY f.id LIMIT 200""")
            .p("from", from).p("until", until).list(DueFollowUp.class);
    }

    @Override
    public int expireFollowUps(LocalDate before) { return db.sql("UPDATE follow_ups SET status = 'EXPIRED' WHERE status = 'SUGGESTED' AND suggested_date < :d").p("d", before).update(); }

    @Override
    public boolean use(String id, String patientId, String appointmentId) {
        return db.sql("UPDATE follow_ups SET status = 'BOOKED', appointment_id = :a WHERE id = :id AND patient_id = :p AND status = 'SUGGESTED'")
            .p("a", appointmentId).p("id", id).p("p", patientId).update() == 1;
    }

    @Override
    public void release(String appointmentId) {
        db.sql("UPDATE follow_ups SET status = 'SUGGESTED', appointment_id = NULL WHERE appointment_id = :a AND status = 'BOOKED'").p("a", appointmentId).update();
    }
}
