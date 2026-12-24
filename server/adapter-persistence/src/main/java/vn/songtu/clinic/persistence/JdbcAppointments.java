package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import vn.songtu.clinic.application.booking.Appointment;
import vn.songtu.clinic.application.booking.Appointment.CancelBy;
import vn.songtu.clinic.application.booking.in.AppointmentView;
import vn.songtu.clinic.application.booking.out.AppointmentStore;
import vn.songtu.clinic.application.booking.out.IdempotencyStore;
import vn.songtu.clinic.application.patient.out.PatientActivity;
import vn.songtu.clinic.application.schedule.out.ShiftAppointments;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.booking.AppointmentStatus;
import vn.songtu.clinic.domain.schedule.Slots.Slot;
import vn.songtu.clinic.domain.shared.Ids;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

public final class JdbcAppointments implements AppointmentStore, IdempotencyStore, ShiftAppointments, PatientActivity {

    private static final String ACTIVE = "('PENDING', 'CONFIRMED', 'CHECKED_IN', 'IN_PROGRESS')";

    static final String VIEW = """
        SELECT a.id, a.code, a.patient_id, p.code AS patient_code, p.full_name AS patient_name, p.dob AS patient_dob, p.phone AS patient_phone,
               a.doctor_id, u.full_name AS doctor_name, a.service_id, sv.name AS service_name, sv.duration_min, a.shift_id, r.code AS room_code, r.name AS room_name,
               a.start_at, a.end_at, a.status, a.source, a.price, a.reason, a.confirm_deadline, a.reschedule_count, a.overbook, a.cancel_by, a.cancel_reason,
               a.checked_in_at, sh.delay_min, sh.status AS shift_status
          FROM appointments a JOIN patients p ON p.id = a.patient_id JOIN doctors d ON d.id = a.doctor_id JOIN users u ON u.id = d.user_id
          JOIN services sv ON sv.id = a.service_id JOIN shifts sh ON sh.id = a.shift_id JOIN rooms r ON r.id = sh.room_id
        """;

    private record Load(String doctorId, int total) { }

    private final Db db;

    public JdbcAppointments(Db db) { this.db = db; }

    @Override
    public void insert(Appointment a, String createdBy, Instant now) {
        db.insert("appointments", "id", a.id(), "code", a.code(), "qr_token", a.qrToken(), "patient_id", a.patientId(), "doctor_id", a.doctorId(),
            "service_id", a.serviceId(), "shift_id", a.shiftId(), "start_at", a.startAt(), "end_at", a.endAt(), "status", a.status(), "source", a.source(),
            "price", a.price(), "reason", a.reason(), "confirm_deadline", a.confirmDeadline(), "overbook", a.overbook(), "checked_in_at", a.checkedInAt(),
            "placed_at", a.placedAt(), "created_by", createdBy, "created_at", now);
    }

    @Override
    public Optional<Appointment> find(String id) { return db.sql("SELECT * FROM appointments WHERE id = :id").p("id", id).one(Appointment.class); }

    @Override
    public Optional<Appointment> lock(String id) { return db.sql("SELECT * FROM appointments WHERE id = :id FOR UPDATE").p("id", id).one(Appointment.class); }

    @Override
    public Optional<AppointmentView> view(String id) { return db.sql(VIEW + " WHERE a.id = :id").p("id", id).one(AppointmentView.class); }

    @Override
    public List<AppointmentView> ofOwner(String userId, int limit) {
        return db.sql(VIEW + " WHERE p.owner_user_id = :u ORDER BY a.start_at DESC LIMIT :n").p("u", userId).p("n", limit).list(AppointmentView.class);
    }

    @Override
    public boolean ownedBy(String id, String userId) {
        return db.sql("SELECT 1 FROM appointments a JOIN patients p ON p.id = a.patient_id WHERE a.id = :id AND p.owner_user_id = :u").p("id", id).p("u", userId).exists();
    }

    @Override
    public Page<AppointmentView> search(LocalDate from, LocalDate to, AppointmentStatus status, String q, int page, int size) {
        String where = " WHERE a.start_at >= :from AND a.start_at < :to AND (:s IS NULL OR a.status = :s) AND (:q = '' OR a.code = :code OR p.phone = :phone OR p.search_name LIKE :name)";
        String text = q == null ? "" : q;
        Db.Query list = db.sql(VIEW + where + " ORDER BY a.start_at, a.id LIMIT :n OFFSET :skip").p("n", size).p("skip", page * size);
        Db.Query count = db.sql("SELECT COUNT(*) FROM appointments a JOIN patients p ON p.id = a.patient_id" + where);
        for (Db.Query one : List.of(list, count)) {
            one.p("from", from == null ? Instant.EPOCH : VnTime.startOf(from)).p("to", to == null ? VnTime.startOf(LocalDate.of(2999, 1, 1)) : VnTime.startOf(to.plusDays(1)))
                .p("s", status).p("q", text).p("code", text.toUpperCase()).p("phone", Text.phone(text)).p("name", "%" + Text.searchable(text).replaceAll("[%_\\\\]", "") + "%");
        }
        return new Page<>(list.list(AppointmentView.class), page, size, count.count());
    }

    @Override
    public List<AppointmentView> activeInShift(String shiftId, Instant from) {
        return db.sql(VIEW + " WHERE a.shift_id = :s AND (a.end_at > :f OR a.status = 'CHECKED_IN') AND a.status IN " + ACTIVE + " ORDER BY a.start_at").p("s", shiftId).p("f", from).list(AppointmentView.class);
    }

    @Override
    public int active(String shiftId, Instant from) {
        return (int) db.sql("SELECT COUNT(*) FROM appointments WHERE shift_id = :s AND (end_at > :f OR status = 'CHECKED_IN') AND status IN " + ACTIVE).p("s", shiftId).p("f", from).count();
    }

    @Override
    public List<AppointmentView> upcoming(String patientId, Instant now) {
        return db.sql(VIEW + " WHERE a.patient_id = :p AND a.end_at > :now AND a.status IN " + ACTIVE + " ORDER BY a.start_at").p("p", patientId).p("now", now).list(AppointmentView.class);
    }

    @Override
    public boolean hasUpcoming(String patientId) {
        return db.sql("SELECT 1 FROM appointments WHERE patient_id = :p AND status IN " + ACTIVE + " LIMIT 1").p("p", patientId).exists();
    }

    @Override
    public int noShows(String patientId, Instant since) {
        return (int) db.sql("SELECT COUNT(*) FROM appointments WHERE patient_id = :p AND status = 'NO_SHOW' AND start_at >= :s").p("p", patientId).p("s", since).count();
    }

    @Override
    public Map<String, Integer> loadByDoctor(LocalDate day) {
        Map<String, Integer> out = new HashMap<>();
        db.sql("SELECT doctor_id, COUNT(*) AS total FROM appointments WHERE start_at >= :a AND start_at < :b AND status <> 'CANCELLED' GROUP BY doctor_id")
            .p("a", VnTime.startOf(day)).p("b", VnTime.startOf(day.plusDays(1))).list(Load.class).forEach(l -> out.put(l.doctorId(), l.total()));
        return out;
    }

    @Override
    public boolean transition(String id, AppointmentStatus from, AppointmentStatus to) {
        return db.sql("UPDATE appointments SET status = :to, confirm_deadline = NULL WHERE id = :id AND status = :from").p("to", to).p("id", id).p("from", from).update() == 1;
    }

    @Override
    public boolean cancel(String id, AppointmentStatus from, CancelBy by, String reason, Instant at) {
        return db.sql("UPDATE appointments SET status = 'CANCELLED', cancel_by = :by, cancel_reason = :r, cancelled_at = :at, confirm_deadline = NULL WHERE id = :id AND status = :from")
            .p("by", by).p("r", reason).p("at", at).p("id", id).p("from", from).update() == 1;
    }

    @Override
    public void move(String id, String doctorId, String shiftId, Instant start, Instant end, long price, boolean count, Instant deadline, Instant placedAt) {
        db.sql("""
                UPDATE appointments SET doctor_id = :d, shift_id = :s, start_at = :a, end_at = :b, price = :p, reschedule_count = reschedule_count + :c,
                       confirm_deadline = :dl, placed_at = :at WHERE id = :id""")
            .p("d", doctorId).p("s", shiftId).p("a", start).p("b", end).p("p", price).p("c", count ? 1 : 0).p("dl", deadline).p("at", placedAt).p("id", id).update();
    }

    @Override
    public void moveVisit(String id, String doctorId, String shiftId) {
        db.sql("UPDATE appointments SET doctor_id = :d, shift_id = :s, overbook = TRUE WHERE id = :id").p("d", doctorId).p("s", shiftId).p("id", id).update();
    }

    @Override
    public void log(String appointmentId, String action, AppointmentStatus from, AppointmentStatus to, String actorId, String note, Instant at) {
        db.insert("appointment_logs", "id", Ids.next(), "appointment_id", appointmentId, "action", action, "from_status", from, "to_status", to,
            "actor_id", actorId, "note", note, "at", at);
    }

    @Override
    public List<Slot> takeable(String doctorId, Instant from, Instant to, String own) {
        return db.sql("""
                SELECT t.id, t.shift_id, t.start_at, t.end_at FROM time_slots t JOIN shifts s ON s.id = t.shift_id AND s.status = 'PUBLISHED'
                 WHERE t.doctor_id = :d AND t.start_at >= :from AND t.start_at < :to AND (t.status = 'OPEN' OR t.appointment_id = :own) ORDER BY t.start_at""")
            .p("d", doctorId).p("from", from).p("to", to).p("own", own).list(Slot.class);
    }

    @Override
    public int hold(Collection<String> slotIds, String appointmentId) {
        return db.sql("UPDATE time_slots SET status = 'HELD', appointment_id = :a WHERE id IN (:ids) AND status = 'OPEN'").p("a", appointmentId).p("ids", slotIds).update();
    }

    @Override
    public void release(String appointmentId, Collection<String> keep, Instant now) {
        db.sql("""
                UPDATE time_slots t JOIN shifts s ON s.id = t.shift_id
                   SET t.appointment_id = NULL, t.status = IF(t.start_at <= :now OR (s.status <> 'PUBLISHED' AND t.end_at > COALESCE(s.cut_from, s.start_at)), 'BLOCKED', 'OPEN')
                 WHERE t.appointment_id = :a AND t.id NOT IN (:keep)""")
            .p("now", now).p("a", appointmentId).p("keep", keep.isEmpty() ? List.of("-") : keep).update();
    }

    @Override
    public List<Appointment> pendingPast(Instant now, int limit) {
        return db.sql("SELECT * FROM appointments WHERE status = 'PENDING' AND confirm_deadline < :now ORDER BY confirm_deadline LIMIT :n").p("now", now).p("n", limit).list(Appointment.class);
    }

    @Override
    public List<Appointment> missed(Instant endedBefore, int limit) {
        return db.sql("""
                SELECT a.* FROM appointments a JOIN shifts s ON s.id = a.shift_id
                 WHERE a.status = 'CONFIRMED' AND a.start_at < :t AND s.status <> 'RESOLVING' AND s.end_at + INTERVAL s.delay_min MINUTE <= :t ORDER BY a.id LIMIT :n""")
            .p("t", endedBefore).p("n", limit).list(Appointment.class);
    }

    @Override
    public List<Appointment> toRemind(Instant now, Instant until, int limit) {
        return db.sql("""
                SELECT a.* FROM appointments a WHERE a.status = 'CONFIRMED' AND a.start_at > :now AND a.start_at <= :until AND a.placed_at <= a.start_at - INTERVAL 24 HOUR
                   AND NOT EXISTS (SELECT 1 FROM email_outbox m WHERE m.dedupe_key = CONCAT('REMINDER:', a.id, ':', TIMESTAMPDIFF(SECOND, '1970-01-01', a.start_at)))
                   AND NOT EXISTS (SELECT 1 FROM call_list c WHERE c.appointment_id = a.id AND c.reason = 'REMINDER') ORDER BY a.start_at LIMIT :n""")
            .p("now", now).p("until", until).p("n", limit).list(Appointment.class);
    }

    @Override
    public void addCall(String appointmentId, String reason, Instant now) {
        db.sql("""
                INSERT INTO call_list (id, appointment_id, reason, created_at) VALUES (:id, :a, :r, :now)
                ON DUPLICATE KEY UPDATE result = NULL, note = NULL, handled_by = NULL, handled_at = NULL, created_at = :now""")
            .p("id", Ids.next()).p("a", appointmentId).p("r", reason).p("now", now).update();
    }

    @Override
    public List<Call> openCalls(Instant since) {
        return db.sql("SELECT * FROM call_list WHERE created_at >= :s AND (result IS NULL OR result = 'NO_ANSWER') ORDER BY created_at").p("s", since).list(Call.class);
    }

    @Override
    public Optional<Call> call(String id) { return db.sql("SELECT * FROM call_list WHERE id = :id FOR UPDATE").p("id", id).one(Call.class); }

    @Override
    public void finishCall(String id, String result, String note, String by, Instant at) {
        db.sql("UPDATE call_list SET result = :r, note = :n, handled_by = :by, handled_at = :at WHERE id = :id").p("r", result).p("n", note).p("by", by).p("at", at).p("id", id).update();
    }

    @Override
    public Optional<Entry> claim(String userId, String key, String hash, Instant now) {
        int inserted = db.sql("INSERT IGNORE INTO idempotency_keys (user_id, idem_key, request_hash, created_at) VALUES (:u, :k, :h, :now)")
            .p("u", userId).p("k", key).p("h", hash).p("now", now).update();
        if (inserted == 1) return Optional.empty();
        // Lệnh thêm ở trên đã chờ lượt trước xong. Đọc thường là đủ; xin khóa ghi ở đây sẽ khóa chéo với lượt gửi trùng khác.
        return db.sql("SELECT request_hash, result_id FROM idempotency_keys WHERE user_id = :u AND idem_key = :k").p("u", userId).p("k", key).one(Entry.class);
    }

    @Override
    public void complete(String userId, String key, String resultId) {
        db.sql("UPDATE idempotency_keys SET result_id = :r WHERE user_id = :u AND idem_key = :k").p("r", resultId).p("u", userId).p("k", key).update();
    }

    @Override
    public int deleteBefore(Instant at) { return db.sql("DELETE FROM idempotency_keys WHERE created_at < :at").p("at", at).update(); }
}
