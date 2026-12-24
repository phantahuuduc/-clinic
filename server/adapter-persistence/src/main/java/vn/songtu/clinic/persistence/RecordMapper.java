package vn.songtu.clinic.persistence;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.jdbc.core.RowMapper;

/** Đọc một dòng vào record theo tên cột (snake_case ↔ camelCase), hoặc vào kiểu đơn từ cột đầu tiên. */
final class RecordMapper<T> implements RowMapper<T> {

    private final Class<T> type;

    RecordMapper(Class<T> type) { this.type = type; }

    @Override
    public T mapRow(ResultSet rs, int rowNum) throws SQLException {
        if (!type.isRecord()) return type.cast(read(rs, 1, type));
        Map<String, Integer> columns = columns(rs.getMetaData());
        RecordComponent[] parts = type.getRecordComponents();
        Class<?>[] types = new Class<?>[parts.length];
        Object[] args = new Object[parts.length];
        for (int i = 0; i < parts.length; i++) {
            types[i] = parts[i].getType();
            Integer column = columns.get(parts[i].getName().toLowerCase(Locale.ROOT));
            if (column == null) throw new IllegalStateException("Câu truy vấn thiếu cột cho " + type.getSimpleName() + "." + parts[i].getName());
            args[i] = read(rs, column, types[i]);
        }
        try {
            var constructor = type.getDeclaredConstructor(types);
            constructor.setAccessible(true);
            return constructor.newInstance(args);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Dòng dữ liệu không hợp lệ cho " + type.getSimpleName(), e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Integer> columns(ResultSetMetaData meta) throws SQLException {
        Map<String, Integer> out = new HashMap<>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            out.put(meta.getColumnLabel(i).replace("_", "").toLowerCase(Locale.ROOT), i);
        }
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object read(ResultSet rs, int i, Class<?> t) throws SQLException {
        Object value;
        if (t == String.class) value = rs.getString(i);
        else if (t == long.class || t == Long.class) value = rs.getLong(i);
        else if (t == int.class || t == Integer.class) value = rs.getInt(i);
        else if (t == boolean.class || t == Boolean.class) value = rs.getBoolean(i);
        else if (t == double.class || t == Double.class) value = rs.getDouble(i);
        else if (t == LocalDate.class) value = rs.getObject(i, LocalDate.class);
        else if (t == LocalTime.class) value = rs.getObject(i, LocalTime.class);
        else if (t == Instant.class) {
            LocalDateTime utc = rs.getObject(i, LocalDateTime.class);
            value = utc == null ? null : utc.toInstant(ZoneOffset.UTC);
        } else if (t.isEnum()) {
            String name = rs.getString(i);
            value = name == null ? null : Enum.valueOf((Class<Enum>) t, name);
        } else throw new IllegalStateException("Chưa hỗ trợ kiểu " + t);
        return !t.isPrimitive() && rs.wasNull() ? null : value;
    }
}
