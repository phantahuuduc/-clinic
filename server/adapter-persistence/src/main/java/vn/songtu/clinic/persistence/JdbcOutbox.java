package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.util.List;
import vn.songtu.clinic.application.notification.Mail;
import vn.songtu.clinic.application.notification.out.Outbox;
import vn.songtu.clinic.domain.shared.Ids;

public final class JdbcOutbox implements Outbox {

    private final Db db;

    public JdbcOutbox(Db db) { this.db = db; }

    @Override
    public void add(Mail m) {
        db.sql("INSERT IGNORE INTO email_outbox (id, dedupe_key, type, to_email, subject, body, ref_id, send_after) "
                + "VALUES (:id, :key, :type, :to, :subject, :body, :ref, :after)")
            .p("id", Ids.next()).p("key", m.dedupeKey()).p("type", m.type()).p("to", m.to()).p("subject", m.subject()).p("body", m.body())
            .p("ref", m.refId()).p("after", m.sendAfter()).update();
    }

    @Override
    public void cancelPending(String refId, String type) {
        db.sql("UPDATE email_outbox SET status = 'CANCELLED', body = '' WHERE ref_id = :ref AND type = :type AND status = 'PENDING'")
            .p("ref", refId).p("type", type).update();
    }

    @Override
    public List<Pending> claimDue(Instant now, int limit) {
        return db.sql("SELECT * FROM email_outbox WHERE status = 'PENDING' AND send_after <= :now ORDER BY send_after LIMIT :n FOR UPDATE SKIP LOCKED")
            .p("now", now).p("n", limit).list(Pending.class);
    }

    @Override
    public void sent(String id, Instant at) {
        db.sql("UPDATE email_outbox SET status = 'SENT', sent_at = :at, body = '', attempts = attempts + 1 WHERE id = :id").p("at", at).p("id", id).update();
    }

    @Override
    public void retry(String id, Instant after) {
        db.sql("UPDATE email_outbox SET attempts = attempts + 1, send_after = :after WHERE id = :id").p("after", after).p("id", id).update();
    }

    @Override
    public void failed(String id) {
        db.sql("UPDATE email_outbox SET status = 'FAILED', body = '', attempts = attempts + 1 WHERE id = :id").p("id", id).update();
    }
}
