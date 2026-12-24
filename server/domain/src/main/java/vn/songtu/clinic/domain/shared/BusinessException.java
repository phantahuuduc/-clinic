package vn.songtu.clinic.domain.shared;

import java.util.Map;

/** Lỗi nghiệp vụ có mã ổn định cho giao diện và câu chữ cho người dùng. */
public final class BusinessException extends RuntimeException {

    public enum Kind { INVALID, CONFLICT, NOT_FOUND, FORBIDDEN, UNAUTHENTICATED, LOCKED, TOO_MANY, TOO_LARGE, UNSUPPORTED_FILE }

    private final Kind kind;
    private final String code;
    private final transient Map<String, String> fields;
    private final transient Map<String, Object> data;

    public BusinessException(Kind kind, String code, String message, Map<String, String> fields, Map<String, Object> data) {
        super(message, null, false, false);
        this.kind = kind;
        this.code = code;
        this.fields = Map.copyOf(fields);
        this.data = Map.copyOf(data);
    }

    public static BusinessException invalid(String code, String message) {
        return new BusinessException(Kind.INVALID, code, message, Map.of(), Map.of());
    }

    public static BusinessException conflict(String code, String message) {
        return new BusinessException(Kind.CONFLICT, code, message, Map.of(), Map.of());
    }

    public static BusinessException conflict(String code, String message, Map<String, Object> data) {
        return new BusinessException(Kind.CONFLICT, code, message, Map.of(), data);
    }

    /** Dùng cả khi dữ liệu có thật nhưng thuộc người khác, để không lộ sự tồn tại. */
    public static BusinessException notFound(String what) {
        return new BusinessException(Kind.NOT_FOUND, "NOT_FOUND", "Không tìm thấy " + what + ".", Map.of(), Map.of());
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(Kind.FORBIDDEN, "FORBIDDEN", message, Map.of(), Map.of());
    }

    public static BusinessException of(Kind kind, String code, String message) {
        return new BusinessException(kind, code, message, Map.of(), Map.of());
    }

    public Kind kind() { return kind; }
    public String code() { return code; }
    public Map<String, String> fields() { return fields; }
    public Map<String, Object> data() { return data; }
}
