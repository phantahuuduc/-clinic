package vn.songtu.clinic.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import vn.songtu.clinic.application.clinic.out.SettingsStore;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.out.AuditTrail;
import vn.songtu.clinic.application.shared.out.Counters;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.shared.Ids;

/** Nhật ký, bộ đếm và cấu hình. */
public final class JdbcShared implements AuditTrail, Counters, SettingsStore {

    static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private final Db db;
    private final Clock clock;

    public JdbcShared(Db db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    @Override
    public void record(Actor actor, String action, String entity, String entityId, Map<String, ?> detail) {
        db.insert("audit_logs", "id", Ids.next(), "at", clock.instant(), "actor_id", actor.userId(), "action", action, "entity", entity,
            "entity_id", entityId, "detail", detail.isEmpty() ? null : write(detail), "ip", actor.ip());
    }

    @Override
    public long next(String name) {
        db.sql("INSERT INTO counters (name, value) VALUES (:name, 1) ON DUPLICATE KEY UPDATE value = value + 1").p("name", name).update();
        return db.sql("SELECT value FROM counters WHERE name = :name").p("name", name).count();
    }

    @Override
    public ClinicSettings load() {
        return db.sql("SELECT value FROM settings WHERE name = 'clinic'").one(String.class)
            .map(json -> read(json, ClinicSettings.class)).orElseGet(ClinicSettings::defaults);
    }

    @Override
    public void save(ClinicSettings settings, Instant now) {
        db.sql("INSERT INTO settings (name, value, updated_at) VALUES ('clinic', :v, :now) ON DUPLICATE KEY UPDATE value = :v, updated_at = :now")
            .p("v", write(settings)).p("now", now).update();
    }

    static String write(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static <T> T read(String json, Class<T> type) {
        try {
            return JSON.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
