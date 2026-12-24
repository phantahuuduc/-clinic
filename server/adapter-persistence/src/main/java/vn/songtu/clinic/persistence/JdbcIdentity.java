package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.util.Optional;
import vn.songtu.clinic.application.identity.User;
import vn.songtu.clinic.application.identity.out.CodeStore;
import vn.songtu.clinic.application.identity.out.RefreshTokenStore;
import vn.songtu.clinic.application.identity.out.UserStore;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.identity.LoginGuard;

public final class JdbcIdentity {

    private JdbcIdentity() { }

    public static final class Users implements UserStore {

        private final Db db;

        public Users(Db db) { this.db = db; }

        @Override
        public void insert(User u, Instant now) {
            db.insert("users", "id", u.id(), "email", u.email(), "phone", u.phone(), "password_hash", u.passwordHash(), "full_name", u.fullName(),
                "role", u.role(), "status", u.status(), "created_at", now);
        }

        @Override
        public Optional<User> find(String id) { return db.sql("SELECT * FROM users WHERE id = :id").p("id", id).one(User.class); }

        @Override
        public Optional<User> lockByLogin(String login) {
            return db.sql("SELECT * FROM users WHERE " + (login.contains("@") ? "email" : "phone") + " = :login FOR UPDATE").p("login", login).one(User.class);
        }

        @Override
        public boolean emailTaken(String email) { return db.sql("SELECT 1 FROM users WHERE email = :v").p("v", email).exists(); }

        @Override
        public boolean phoneTaken(String phone) { return db.sql("SELECT 1 FROM users WHERE phone = :v").p("v", phone).exists(); }

        @Override
        public boolean anyWithRole(Role role) { return db.sql("SELECT 1 FROM users WHERE role = :r LIMIT 1").p("r", role).exists(); }

        @Override
        public void saveGuard(String id, LoginGuard g) {
            db.sql("UPDATE users SET failed_count = :c, failed_since = :s, locked_until = :l WHERE id = :id")
                .p("c", g.failedCount()).p("s", g.failedSince()).p("l", g.lockedUntil()).p("id", id).update();
        }

        @Override
        public void setPassword(String id, String hash) {
            db.sql("UPDATE users SET password_hash = :h, token_epoch = token_epoch + 1, status = IF(status = 'INVITED', 'ACTIVE', status) WHERE id = :id")
                .p("h", hash).p("id", id).update();
        }

        @Override
        public void setStatus(String id, User.Status status) {
            db.sql("UPDATE users SET status = :s, token_epoch = token_epoch + 1 WHERE id = :id").p("s", status).p("id", id).update();
        }

        @Override
        public void savePending(PendingRegistration p, Instant now) {
            db.sql("DELETE FROM pending_registrations WHERE email = :e").p("e", p.email()).update();
            db.insert("pending_registrations", "email", p.email(), "phone", p.phone(), "password_hash", p.passwordHash(), "full_name", p.fullName(),
                "dob", p.dob(), "gender", p.gender(), "policy_version", p.policyVersion(), "ip", p.ip(), "created_at", now);
        }

        @Override
        public Optional<PendingRegistration> takePending(String email) {
            Optional<PendingRegistration> found = db.sql("SELECT * FROM pending_registrations WHERE email = :e FOR UPDATE").p("e", email).one(PendingRegistration.class);
            db.sql("DELETE FROM pending_registrations WHERE email = :e").p("e", email).update();
            return found;
        }
    }

    public static final class RefreshTokens implements RefreshTokenStore {

        private final Db db;

        public RefreshTokens(Db db) { this.db = db; }

        @Override
        public void insert(RefreshToken t) {
            db.insert("refresh_tokens", "id", t.id(), "user_id", t.userId(), "token_hash", t.tokenHash(), "family_id", t.familyId(), "expires_at", t.expiresAt());
        }

        @Override
        public Optional<RefreshToken> lockByHash(String hash) {
            return db.sql("SELECT * FROM refresh_tokens WHERE token_hash = :h FOR UPDATE").p("h", hash).one(RefreshToken.class);
        }

        @Override
        public void markRotated(String id, Instant at) {
            db.sql("UPDATE refresh_tokens SET rotated_at = :at WHERE id = :id").p("at", at).p("id", id).update();
        }

        @Override
        public void revokeFamily(String familyId, Instant at) {
            db.sql("UPDATE refresh_tokens SET revoked_at = :at WHERE family_id = :f AND revoked_at IS NULL").p("at", at).p("f", familyId).update();
        }

        @Override
        public void revokeAll(String userId, Instant at) {
            db.sql("UPDATE refresh_tokens SET revoked_at = :at WHERE user_id = :u AND revoked_at IS NULL").p("at", at).p("u", userId).update();
        }
    }

    public static final class Codes implements CodeStore {

        private final Db db;

        public Codes(Db db) { this.db = db; }

        @Override
        public void insert(Code c) {
            db.insert("one_time_codes", "id", c.id(), "purpose", c.purpose(), "subject", c.subject(), "code_hash", c.codeHash(), "expires_at", c.expiresAt());
        }

        @Override
        public Optional<Code> lockLatest(String purpose, String subject) {
            return db.sql("SELECT * FROM one_time_codes WHERE purpose = :p AND subject = :s AND used_at IS NULL ORDER BY id DESC LIMIT 1 FOR UPDATE")
                .p("p", purpose).p("s", subject).one(Code.class);
        }

        @Override
        public Optional<Code> lockByHash(String purpose, String hash, Instant now) {
            return db.sql("SELECT * FROM one_time_codes WHERE purpose = :p AND code_hash = :h AND used_at IS NULL AND expires_at > :now FOR UPDATE")
                .p("p", purpose).p("h", hash).p("now", now).one(Code.class);
        }

        @Override
        public void countAttempt(String id) { db.sql("UPDATE one_time_codes SET attempts = attempts + 1 WHERE id = :id").p("id", id).update(); }

        @Override
        public void markUsed(String id, Instant at) { db.sql("UPDATE one_time_codes SET used_at = :at WHERE id = :id").p("at", at).p("id", id).update(); }

        @Override
        public void invalidate(String purpose, String subject, Instant at) {
            db.sql("UPDATE one_time_codes SET used_at = :at WHERE purpose = :p AND subject = :s AND used_at IS NULL")
                .p("at", at).p("p", purpose).p("s", subject).update();
        }
    }
}
