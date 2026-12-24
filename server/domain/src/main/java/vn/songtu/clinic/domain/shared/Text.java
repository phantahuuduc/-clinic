package vn.songtu.clinic.domain.shared;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Chuẩn hóa chữ tiếng Việt, số điện thoại, email. */
public final class Text {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern PHONE = Pattern.compile("0\\d{9}");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+");

    private Text() { }

    public static String clean(String raw) {
        return raw == null ? null : SPACES.matcher(raw.strip()).replaceAll(" ");
    }

    public static String cleanOrNull(String raw) {
        String s = clean(raw);
        return s == null || s.isEmpty() ? null : s;
    }

    /** Bỏ dấu, viết thường: “Đỗ Ánh” thành “do anh”. Dùng cho tìm kiếm và so trùng. */
    public static String searchable(String raw) {
        if (raw == null) return "";
        String flat = MARKS.matcher(Normalizer.normalize(raw, Normalizer.Form.NFD)).replaceAll("");
        return clean(flat.replace('đ', 'd').replace('Đ', 'D')).toLowerCase(Locale.ROOT);
    }

    /** Trả về dạng 0xxxxxxxxx, hoặc null nếu không phải số điện thoại Việt Nam 10 số. */
    public static String phone(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("[\\s.()-]", "");
        if (digits.startsWith("+84")) digits = "0" + digits.substring(3);
        else if (digits.startsWith("84") && digits.length() == 11) digits = "0" + digits.substring(2);
        return PHONE.matcher(digits).matches() ? digits : null;
    }

    public static String email(String raw) {
        if (raw == null) return null;
        String s = raw.strip().toLowerCase(Locale.ROOT);
        return s.length() <= 120 && EMAIL.matcher(s).matches() ? s : null;
    }

    /** “Nguyễn Thu Hà” thành “Hà N.”, dùng khi hiện đánh giá công khai (QT-21). */
    public static String shortName(String fullName) {
        String[] parts = clean(fullName).split(" ");
        return parts.length == 1 ? parts[0] : parts[parts.length - 1] + " " + parts[0].charAt(0) + ".";
    }
}
