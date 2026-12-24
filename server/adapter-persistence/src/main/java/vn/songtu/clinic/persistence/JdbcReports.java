package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.report.in.ReportUseCases.AuditEntry;
import vn.songtu.clinic.application.report.in.ReportUseCases.AuditFilter;
import vn.songtu.clinic.application.report.in.ReportUseCases.Revenue;
import vn.songtu.clinic.application.report.in.ReportUseCases.Visits;
import vn.songtu.clinic.application.report.out.ReportStore;
import vn.songtu.clinic.application.shared.Page;
import vn.songtu.clinic.domain.shared.Text;
import vn.songtu.clinic.domain.shared.VnTime;

/** Báo cáo đọc thẳng nhiều bảng, là ngoại lệ đã ghi ở mục 2 của SDS. */
public final class JdbcReports implements ReportStore {

    /** Việt Nam không đổi giờ theo mùa nên cộng cố định 7 giờ là đúng ngày. */
    private static final String VN_DAY = "DATE(%s + INTERVAL 7 HOUR)";

    private static final String MONEY = """
        COALESCE(SUM(IF(p.kind = 'PAY' AND p.method = 'CASH', p.amount, 0)), 0) AS cash, COALESCE(SUM(IF(p.kind = 'PAY' AND p.method = 'TRANSFER', p.amount, 0)), 0) AS transfer,
        COALESCE(SUM(IF(p.kind = 'REFUND', p.amount, 0)), 0) AS refunded, COALESCE(SUM(IF(p.kind = 'PAY', p.amount, -p.amount)), 0) AS net
          FROM payments p JOIN invoices i ON i.id = p.invoice_id JOIN appointments a ON a.id = i.appointment_id""";

    private final Db db;

    public JdbcReports(Db db) { this.db = db; }

    @Override
    public List<Visits> visits(LocalDate from, LocalDate to, String doctorUserId) {
        return range(db.sql("SELECT " + VN_DAY.formatted("a.start_at") + """
             AS `from`, u.full_name AS name, COUNT(*) AS total, SUM(a.status = 'COMPLETED') AS completed,
                   SUM(a.status = 'CANCELLED' AND a.cancel_by = 'PATIENT') AS cancelled_by_patient, SUM(a.status = 'CANCELLED' AND a.cancel_by <> 'PATIENT') AS cancelled_by_clinic,
                   SUM(a.status = 'NO_SHOW') AS no_show, SUM(a.source = 'WALK_IN') AS walk_in
              FROM appointments a JOIN doctors d ON d.id = a.doctor_id JOIN users u ON u.id = d.user_id
             WHERE a.start_at >= :from AND a.start_at < :to AND (:u IS NULL OR d.user_id = :u) GROUP BY 1, u.id, u.full_name ORDER BY 1"""), from, to).p("u", doctorUserId).list(Visits.class);
    }

    @Override
    public List<Revenue> revenueByDoctor(LocalDate from, LocalDate to) {
        return range(db.sql("SELECT " + VN_DAY.formatted("p.at") + " AS `from`, u.full_name AS name, " + MONEY
            + " JOIN doctors d ON d.id = a.doctor_id JOIN users u ON u.id = d.user_id WHERE p.at >= :from AND p.at < :to GROUP BY 1, u.id, u.full_name ORDER BY 1"), from, to).list(Revenue.class);
    }

    @Override
    public List<Revenue> revenueByService(LocalDate from, LocalDate to) {
        return range(db.sql("SELECT CAST(NULL AS DATE) AS `from`, s.name, " + MONEY
            + " JOIN services s ON s.id = a.service_id WHERE p.at >= :from AND p.at < :to GROUP BY s.id, s.name ORDER BY net DESC, s.name"), from, to).list(Revenue.class);
    }

    @Override
    public long discounted(LocalDate from, LocalDate to) {
        return range(db.sql("SELECT COALESCE(SUM(discount), 0) FROM invoices WHERE status <> 'VOID' AND issued_at >= :from AND issued_at < :to"), from, to).count();
    }

    @Override
    public long unpaid() { return db.sql("SELECT COALESCE(SUM(total - paid), 0) FROM invoices WHERE status IN ('ISSUED', 'PARTIAL')").count(); }

    @Override
    public Page<AuditEntry> auditLog(AuditFilter f, int page, int size) {
        String from = """
             FROM audit_logs l LEFT JOIN users u ON u.id = l.actor_id
             WHERE l.at >= :from AND l.at < :to AND (:action IS NULL OR l.action = :action) AND (:entity IS NULL OR l.entity = :entity)
               AND (:entityId IS NULL OR l.entity_id = :entityId) AND (:actor IS NULL OR u.full_name LIKE :actor)""";
        Db.Query list = db.sql("SELECT l.id, l.at, u.full_name AS actor_name, u.role AS actor_role, l.action, l.entity, l.entity_id, l.detail, l.ip " + from + " ORDER BY l.at DESC, l.id DESC LIMIT :n OFFSET :skip")
            .p("n", size).p("skip", page * size);
        Db.Query count = db.sql("SELECT COUNT(*) " + from);
        String actor = Text.cleanOrNull(f.actor());
        for (Db.Query q : List.of(list, count)) {
            q.p("from", f.from() == null ? Instant.EPOCH : VnTime.startOf(f.from())).p("to", VnTime.startOf(f.to() == null ? LocalDate.of(2999, 1, 1) : f.to().plusDays(1)))
                .p("action", Text.cleanOrNull(f.action())).p("entity", Text.cleanOrNull(f.entity())).p("entityId", Text.cleanOrNull(f.entityId()))
                .p("actor", actor == null ? null : "%" + actor.replaceAll("[%_\\\\]", "") + "%");
        }
        return new Page<>(list.list(AuditEntry.class), page, size, count.count());
    }

    private static Db.Query range(Db.Query q, LocalDate from, LocalDate to) { return q.p("from", VnTime.startOf(from)).p("to", VnTime.startOf(to.plusDays(1))); }
}
