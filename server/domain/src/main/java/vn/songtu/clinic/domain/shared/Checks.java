package vn.songtu.clinic.domain.shared;

import java.util.LinkedHashMap;
import java.util.Map;

/** Gom mọi lỗi nhập liệu rồi báo một lần, để người dùng không phải sửa từng ô. */
public final class Checks {

    private final Map<String, String> errors = new LinkedHashMap<>();

    public Checks that(boolean ok, String field, String message) {
        if (!ok) errors.putIfAbsent(field, message);
        return this;
    }

    public Checks text(String value, String field, String label, int max) {
        that(value != null && !value.isBlank(), field, label + " không được để trống.");
        return optional(value, field, label, max);
    }

    public Checks optional(String value, String field, String label, int max) {
        return that(value == null || value.length() <= max, field, label + " tối đa " + max + " ký tự.");
    }

    public void done() {
        if (errors.isEmpty()) return;
        String first = errors.values().iterator().next();
        throw new BusinessException(BusinessException.Kind.INVALID, "INVALID", first, errors, Map.of());
    }
}
