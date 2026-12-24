package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.util.Optional;
import vn.songtu.clinic.application.review.in.ReviewUseCases.AdminReview;
import vn.songtu.clinic.application.review.out.ReviewStore;
import vn.songtu.clinic.application.shared.Page;

public final class JdbcReviews implements ReviewStore {

    private final Db db;

    public JdbcReviews(Db db) { this.db = db; }

    @Override
    public Optional<Visit> completedVisit(String id) {
        return db.sql("SELECT a.doctor_id, e.completed_at FROM appointments a JOIN encounters e ON e.appointment_id = a.id WHERE a.id = :id AND a.status = 'COMPLETED'").p("id", id).one(Visit.class);
    }

    @Override
    public Optional<Review> byAppointment(String id) { return db.sql("SELECT * FROM reviews WHERE appointment_id = :id").p("id", id).one(Review.class); }

    @Override
    public boolean insert(String id, String appointmentId, String doctorId, int stars, String comment, Instant now) {
        return db.sql("INSERT IGNORE INTO reviews (id, appointment_id, doctor_id, stars, comment, created_at, updated_at) VALUES (:id, :a, :d, :s, :c, :now, :now)")
            .p("id", id).p("a", appointmentId).p("d", doctorId).p("s", stars).p("c", comment).p("now", now).update() == 1;
    }

    @Override
    public void update(String id, int stars, String comment, Instant now) {
        db.sql("UPDATE reviews SET stars = :s, comment = :c, updated_at = :now WHERE id = :id").p("s", stars).p("c", comment).p("now", now).p("id", id).update();
    }

    @Override
    public Page<Shown> ofDoctor(String doctorId, int page, int size) {
        String where = " WHERE r.doctor_id = :d AND r.hidden_reason IS NULL";
        return new Page<>(db.sql("SELECT p.full_name, r.stars, r.comment, r.created_at FROM reviews r JOIN appointments a ON a.id = r.appointment_id JOIN patients p ON p.id = a.patient_id"
            + where + " ORDER BY r.created_at DESC, r.id DESC LIMIT :n OFFSET :skip").p("d", doctorId).p("n", size).p("skip", page * size).list(Shown.class), page, size,
            db.sql("SELECT COUNT(*) FROM reviews r" + where).p("d", doctorId).count());
    }

    @Override
    public Page<AdminReview> all(Integer stars, int page, int size) {
        return new Page<>(db.sql("""
                SELECT r.id, a.code AS appointment_code, p.full_name AS patient_name, u.full_name AS doctor_name, r.stars, r.comment, r.created_at, r.hidden_reason
                  FROM reviews r JOIN appointments a ON a.id = r.appointment_id JOIN patients p ON p.id = a.patient_id JOIN doctors d ON d.id = r.doctor_id JOIN users u ON u.id = d.user_id
                 WHERE :s IS NULL OR r.stars = :s ORDER BY r.created_at DESC, r.id DESC LIMIT :n OFFSET :skip""").p("s", stars).p("n", size).p("skip", page * size).list(AdminReview.class), page, size,
            db.sql("SELECT COUNT(*) FROM reviews WHERE :s IS NULL OR stars = :s").p("s", stars).count());
    }

    @Override
    public boolean hide(String id, String reason) {
        if (!db.sql("SELECT 1 FROM reviews WHERE id = :id").p("id", id).exists()) return false;
        db.sql("UPDATE reviews SET hidden_reason = :r WHERE id = :id").p("r", reason).p("id", id).update();
        return true;
    }
}
