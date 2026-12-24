package vn.songtu.clinic.persistence;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.application.catalog.in.CatalogUseCases.Holiday;
import vn.songtu.clinic.application.schedule.Shift;
import vn.songtu.clinic.application.schedule.in.ScheduleUseCases.ShiftView;
import vn.songtu.clinic.application.schedule.out.ShiftStore;
import vn.songtu.clinic.domain.schedule.ShiftStatus;
import vn.songtu.clinic.domain.shared.Ids;

public final class JdbcShifts implements ShiftStore {

    private final Db db;

    public JdbcShifts(Db db) { this.db = db; }

    @Override
    public void lockDoctorAndRoom(String doctorId, String roomId) {
        db.sql("SELECT id FROM doctors WHERE id = :id FOR UPDATE").p("id", doctorId).list(String.class);
        db.sql("SELECT id FROM rooms WHERE id = :id FOR UPDATE").p("id", roomId).list(String.class);
    }

    @Override
    public List<Shift> overlapping(String doctorId, String roomId, Instant start, Instant end, String except) {
        return db.sql("""
                SELECT * FROM shifts WHERE status IN ('PUBLISHED', 'RESOLVING') AND (doctor_id = :d OR room_id = :r)
                   AND start_at < :end AND end_at > :start AND id <> :x ORDER BY start_at""")
            .p("d", doctorId).p("r", roomId).p("start", start).p("end", end).p("x", except).list(Shift.class);
    }

    @Override
    public void insert(Shift s) {
        db.insert("shifts", "id", s.id(), "doctor_id", s.doctorId(), "room_id", s.roomId(), "work_date", s.workDate(), "start_at", s.startAt(), "end_at", s.endAt(),
            "slot_min", s.slotMin(), "walk_in_limit", s.walkInLimit(), "status", s.status(), "series_id", s.seriesId());
    }

    @Override
    public Optional<Shift> find(String id) { return db.sql("SELECT * FROM shifts WHERE id = :id").p("id", id).one(Shift.class); }

    @Override
    public Optional<Shift> lock(String id) { return db.sql("SELECT * FROM shifts WHERE id = :id FOR UPDATE").p("id", id).one(Shift.class); }

    @Override
    public boolean changeStatus(String id, ShiftStatus from, ShiftStatus to) {
        return db.sql("UPDATE shifts SET status = :to WHERE id = :id AND status = :from").p("to", to).p("id", id).p("from", from).update() == 1;
    }

    @Override
    public void beginCut(String id, Instant from, String reason) {
        db.sql("UPDATE shifts SET cut_from = :f, cancel_reason = :r WHERE id = :id").p("f", from).p("r", reason).p("id", id).update();
    }

    @Override
    public void finishTrim(String id, Instant newEnd) {
        db.sql("UPDATE shifts SET end_at = :e, cut_from = NULL WHERE id = :id").p("e", newEnd).p("id", id).update();
    }

    @Override
    public void delete(String id) { db.sql("DELETE FROM shifts WHERE id = :id").p("id", id).update(); }

    @Override
    public void setDelay(String id, int minutes) { db.sql("UPDATE shifts SET delay_min = :m WHERE id = :id").p("m", minutes).p("id", id).update(); }

    @Override
    public void insertSlots(Shift s, List<Instant> starts) {
        for (Instant t : starts) {
            db.insert("time_slots", "id", Ids.next(), "shift_id", s.id(), "doctor_id", s.doctorId(), "start_at", t, "end_at", t.plus(Duration.ofMinutes(s.slotMin())), "status", "OPEN");
        }
    }

    @Override
    public void blockOpenSlots(String shiftId, Instant from) {
        db.sql("UPDATE time_slots SET status = 'BLOCKED' WHERE shift_id = :s AND end_at > :f AND status = 'OPEN'").p("s", shiftId).p("f", from).update();
    }

    @Override
    public void deleteSlots(String shiftId, Instant from) {
        db.sql("DELETE FROM time_slots WHERE shift_id = :s AND end_at > :f").p("s", shiftId).p("f", from).update();
    }

    @Override
    public List<OpenSlot> openSlots(String serviceId, String doctorId, Instant from, Instant to) {
        return db.sql("""
                SELECT t.id, t.shift_id, t.doctor_id, t.start_at, t.end_at
                  FROM doctor_services ds JOIN time_slots t ON t.doctor_id = ds.doctor_id JOIN shifts s ON s.id = t.shift_id AND s.status = 'PUBLISHED'
                 WHERE ds.service_id = :sv AND t.status = 'OPEN' AND t.start_at >= :from AND t.start_at < :to AND (:d IS NULL OR t.doctor_id = :d) ORDER BY t.doctor_id, t.start_at""")
            .p("from", from).p("to", to).p("sv", serviceId).p("d", doctorId).list(OpenSlot.class);
    }

    @Override
    public List<ShiftView> list(LocalDate from, LocalDate to, String doctorId) {
        return db.sql("""
                SELECT s.*, u.full_name AS doctor_name, r.code AS room_code,
                       (SELECT COUNT(*) FROM time_slots t WHERE t.shift_id = s.id AND t.status = 'OPEN') AS open_slots,
                       (SELECT COUNT(*) FROM time_slots t WHERE t.shift_id = s.id AND t.status = 'HELD') AS held_slots
                  FROM shifts s JOIN doctors d ON d.id = s.doctor_id JOIN users u ON u.id = d.user_id JOIN rooms r ON r.id = s.room_id
                 WHERE s.work_date BETWEEN :from AND :to AND (:d IS NULL OR s.doctor_id = :d) ORDER BY s.start_at, r.code""")
            .p("from", from).p("to", to).p("d", doctorId).list(ShiftView.class);
    }

    @Override
    public List<Shift> publishedOn(LocalDate day) {
        return db.sql("SELECT * FROM shifts WHERE work_date = :d AND status = 'PUBLISHED' ORDER BY id").p("d", day).list(Shift.class);
    }

    @Override
    public List<Shift> upcoming(String doctorId, Instant from) {
        return db.sql("SELECT * FROM shifts WHERE doctor_id = :d AND end_at > :f AND status <> 'CANCELLED' ORDER BY start_at").p("d", doctorId).p("f", from).list(Shift.class);
    }

    @Override
    public List<Holiday> holidays(LocalDate from) { return db.sql("SELECT * FROM holidays WHERE day >= :d ORDER BY day").p("d", from).list(Holiday.class); }

    @Override
    public Optional<Holiday> holiday(LocalDate day) { return db.sql("SELECT * FROM holidays WHERE day = :d").p("d", day).one(Holiday.class); }

    @Override
    public void saveHoliday(Holiday h) {
        db.sql("INSERT INTO holidays (day, name) VALUES (:d, :n) ON DUPLICATE KEY UPDATE name = :n").p("d", h.day()).p("n", h.name()).update();
    }

    @Override
    public boolean deleteHoliday(LocalDate day) { return db.sql("DELETE FROM holidays WHERE day = :d").p("d", day).update() == 1; }
}
