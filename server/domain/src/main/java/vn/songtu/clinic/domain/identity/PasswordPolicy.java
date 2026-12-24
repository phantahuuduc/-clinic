package vn.songtu.clinic.domain.identity;

import vn.songtu.clinic.domain.shared.Checks;

public final class PasswordPolicy {

    private PasswordPolicy() { }

    /** TK-03: tối thiểu 8 ký tự, có chữ và số. BCrypt chỉ đọc 72 byte đầu nên chặn mật khẩu dài hơn. */
    public static boolean accepts(String password) {
        return password != null && password.length() >= 8
            && password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72
            && password.chars().anyMatch(Character::isLetter)
            && password.chars().anyMatch(Character::isDigit);
    }

    public static void require(Checks checks, String password, String field) {
        checks.that(accepts(password), field, "Mật khẩu cần 8 đến 72 ký tự, có cả chữ và số.");
    }
}
