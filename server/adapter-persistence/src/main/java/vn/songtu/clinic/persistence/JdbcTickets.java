package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.reception.Ticket;
import vn.songtu.clinic.application.reception.in.ReceptionViews.QueueEntry;
import vn.songtu.clinic.application.reception.in.ReceptionViews.ShiftInfo;
import vn.songtu.clinic.application.reception.out.TicketStore;
import vn.songtu.clinic.domain.reception.PriorityReason;
import vn.songtu.clinic.domain.reception.TicketStatus;

public final class JdbcTickets implements TicketStore {

    private static final String VIEW = """
        SELECT q.id, q.appointment_id, CONCAT(r.code, '-', LPAD(q.number, 2, '0')) AS label, q.number, q.status, q.priority_reason, q.order_at, q.call_count, q.called_at,
               q.weight_kg, q.companion_name, a.patient_id, p.full_name AS patient_name, p.dob AS patient_dob, p.allergy_status, a.doctor_id, u.full_name AS doctor_name,
               s.name AS service_name, a.start_at, a.checked_in_at, a.status AS appointment_status, a.source, a.overbook, a.shift_id
          FROM queue_tickets q JOIN rooms r ON r.id = q.room_id JOIN appointments a ON a.id = q.appointment_id JOIN patients p ON p.id = a.patient_id
          JOIN doctors d ON d.id = a.doctor_id JOIN users u ON u.id = d.user_id JOIN services s ON s.id = a.service_id
        """;

    private final Db db;

    public JdbcTickets(Db db) { this.db = db; }

    @Override
    public int nextNumber(String roomId, LocalDate day) {
        db.sql("INSERT INTO ticket_counters (room_id, work_date, last_no) VALUES (:r, :d, 1) ON DUPLICATE KEY UPDATE last_no = last_no + 1").p("r", roomId).p("d", day).update();
        return (int) db.sql("SELECT last_no FROM ticket_counters WHERE room_id = :r AND work_date = :d").p("r", roomId).p("d", day).count();
    }

    @Override
    public void insert(Ticket t, Instant checkedInAt) {
        db.insert("queue_tickets", "id", t.id(), "appointment_id", t.appointmentId(), "room_id", t.roomId(), "work_date", t.workDate(), "number", t.number(),
            "status", t.status(), "priority_reason", t.priorityReason(), "order_at", t.orderAt(), "weight_kg", t.weightKg(), "companion_name", t.companionName());
        db.sql("UPDATE appointments SET checked_in_at = COALESCE(checked_in_at, :now) WHERE id = :a").p("now", checkedInAt).p("a", t.appointmentId()).update();
    }

    @Override
    public Optional<Ticket> lock(String id) { return db.sql("SELECT * FROM queue_tickets WHERE id = :id FOR UPDATE").p("id", id).one(Ticket.class); }

    @Override
    public Optional<Ticket> ofAppointment(String id) { return db.sql("SELECT * FROM queue_tickets WHERE appointment_id = :id").p("id", id).one(Ticket.class); }

    @Override
    public Optional<QueueEntry> view(String id) { return db.sql(VIEW + " WHERE q.id = :id").p("id", id).one(QueueEntry.class); }

    @Override
    public List<QueueEntry> ofDay(LocalDate day, String doctorId) {
        return db.sql(VIEW + " WHERE q.work_date = :day AND q.status <> 'CANCELLED' AND (:d IS NULL OR a.doctor_id = :d)").p("day", day).p("d", doctorId).list(QueueEntry.class);
    }

    @Override
    public List<ShiftInfo> shiftsOf(LocalDate day) {
        return db.sql("""
                SELECT s.id AS shift_id, s.room_id, s.doctor_id, u.full_name AS doctor_name, s.start_at, s.end_at, s.delay_min, s.walk_in_limit,
                       (SELECT COUNT(*) FROM appointments a WHERE a.shift_id = s.id AND a.overbook AND a.status <> 'CANCELLED') AS overbooked
                  FROM shifts s JOIN doctors d ON d.id = s.doctor_id JOIN users u ON u.id = d.user_id
                 WHERE s.work_date = :day AND s.status IN ('PUBLISHED', 'RESOLVING') ORDER BY s.start_at""").p("day", day).list(ShiftInfo.class);
    }

    @Override
    public boolean transition(String id, TicketStatus from, TicketStatus to) {
        return db.sql("UPDATE queue_tickets SET status = :to WHERE id = :id AND status = :from").p("to", to).p("id", id).p("from", from).update() == 1;
    }

    @Override
    public void called(String id, Instant at) {
        db.sql("UPDATE queue_tickets SET call_count = call_count + 1, called_at = :at WHERE id = :id").p("at", at).p("id", id).update();
    }

    @Override
    public void setOrder(String id, Instant orderAt) {
        db.sql("UPDATE queue_tickets SET order_at = :o, call_count = 0 WHERE id = :id").p("o", orderAt).p("id", id).update();
    }

    @Override
    public void setPriority(String id, PriorityReason reason) { db.sql("UPDATE queue_tickets SET priority_reason = :r WHERE id = :id").p("r", reason).p("id", id).update(); }

    @Override
    public void setChildDetails(String id, Double weight, String companion) {
        db.sql("UPDATE queue_tickets SET weight_kg = :w, companion_name = :c WHERE id = :id").p("w", weight).p("c", companion).p("id", id).update();
    }

    @Override
    public void moveTo(String id, String roomId, int number, Instant orderAt) {
        db.sql("UPDATE queue_tickets SET room_id = :r, number = :n, order_at = :o, status = 'WAITING', call_count = 0 WHERE id = :id")
            .p("r", roomId).p("n", number).p("o", orderAt).p("id", id).update();
    }

    @Override
    public List<String> skippedAfterShift(Instant endedBefore) {
        return db.sql("""
                SELECT q.id FROM queue_tickets q JOIN appointments a ON a.id = q.appointment_id AND a.status = 'CHECKED_IN' JOIN shifts s ON s.id = a.shift_id
                 WHERE q.status = 'SKIPPED' AND s.end_at + INTERVAL s.delay_min MINUTE <= :t""").p("t", endedBefore).list(String.class);
    }

    @Override
    public List<String> leftFromBefore(LocalDate today) {
        return db.sql("""
                SELECT q.id FROM queue_tickets q JOIN appointments a ON a.id = q.appointment_id AND a.status = 'CHECKED_IN'
                 WHERE q.work_date < :d AND q.status IN ('WAITING', 'CALLED', 'SKIPPED')""").p("d", today).list(String.class);
    }

    @Override
    public List<String> findAppointments(String qr, String code, String phone, Instant from, Instant to) {
        if (qr != null) return db.sql("SELECT id FROM appointments WHERE qr_token = :q").p("q", qr).list(String.class);
        return db.sql("""
                SELECT a.id FROM appointments a JOIN patients p ON p.id = a.patient_id LEFT JOIN users u ON u.id = p.owner_user_id
                 WHERE a.code = :code OR ((p.phone = :phone OR u.phone = :phone) AND a.start_at >= :from AND a.start_at < :to
                       AND a.status IN ('PENDING', 'CONFIRMED', 'CHECKED_IN', 'IN_PROGRESS')) ORDER BY a.start_at LIMIT 20""")
            .p("code", code).p("phone", phone).p("from", from).p("to", to).list(String.class);
    }

    @Override
    public int overbooked(String shiftId) {
        return (int) db.sql("SELECT COUNT(*) FROM appointments WHERE shift_id = :s AND overbook AND status <> 'CANCELLED'").p("s", shiftId).count();
    }
}
