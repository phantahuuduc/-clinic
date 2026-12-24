package vn.songtu.clinic.persistence;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Lớp mỏng trên JdbcClient: đổi Instant sang giờ UTC, enum sang tên, đọc dòng vào record. */
public final class Db {

    private final JdbcClient jdbc;

    public Db(JdbcClient jdbc) { this.jdbc = jdbc; }

    public Query sql(String sql) { return new Query(jdbc.sql(sql)); }

    /** Thêm một dòng từ các cặp cột, giá trị. Tên cột là hằng trong mã, không nhận từ người dùng. */
    public int insert(String table, Object... pairs) {
        StringBuilder columns = new StringBuilder();
        StringBuilder values = new StringBuilder();
        for (int i = 0; i < pairs.length; i += 2) {
            columns.append(i == 0 ? "" : ", ").append(pairs[i]);
            values.append(i == 0 ? "" : ", ").append(":").append(pairs[i]);
        }
        Query q = sql("INSERT INTO " + table + " (" + columns + ") VALUES (" + values + ")");
        for (int i = 0; i < pairs.length; i += 2) q.p((String) pairs[i], pairs[i + 1]);
        return q.update();
    }

    static Object toSql(Object value) {
        if (value instanceof Instant at) return LocalDateTime.ofInstant(at, ZoneOffset.UTC);
        if (value instanceof Enum<?> e) return e.name();
        if (value instanceof Collection<?> many) return many.stream().map(Db::toSql).toList();
        return value;
    }

    public static final class Query {

        private JdbcClient.StatementSpec spec;

        private Query(JdbcClient.StatementSpec spec) { this.spec = spec; }

        public Query p(String name, Object value) {
            spec = spec.param(name, toSql(value));
            return this;
        }

        public <T> List<T> list(Class<T> type) { return spec.query(new RecordMapper<>(type)).list(); }
        public <T> Optional<T> one(Class<T> type) { return list(type).stream().findFirst(); }
        public int update() { return spec.update(); }
        public long count() { return one(Long.class).orElse(0L); }
        public boolean exists() { return !spec.query((rs, i) -> 1).list().isEmpty(); }
    }
}
