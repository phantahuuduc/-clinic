package vn.songtu.clinic.domain.assistant;

import java.util.Collection;
import java.util.regex.Pattern;

/** Che thông tin định danh trước khi một câu rời khỏi hệ thống (TL-02). */
public final class PrivateData {

    private static final Pattern EMAIL = Pattern.compile("[\\w.%+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(\\+?84|0)([ .-]?\\d){9}(?!\\d)");
    private static final Pattern IDENTITY = Pattern.compile("(?<!\\d)(\\d{12}|\\d{9})(?!\\d)");
    private static final Pattern CODE = Pattern.compile("(?i)(?<!\\w)((?:PK|ST)-[A-Z0-9]{4,}|BN\\d{4,}|DT-\\d{4}-\\d+|PT\\d{6,})(?!\\w)");

    private PrivateData() { }

    /** @param names họ tên đã biết của người đang hỏi và người thân */
    public static String mask(String text, Collection<String> names) {
        String s = text;
        for (String n : names) if (n != null && n.contains(" ")) s = s.replaceAll("(?iu)" + Pattern.quote(n), "[tên]");
        s = EMAIL.matcher(s).replaceAll("[email]");
        s = PHONE.matcher(s).replaceAll("[số điện thoại]");
        s = IDENTITY.matcher(s).replaceAll("[số giấy tờ]");
        return CODE.matcher(s).replaceAll("[mã]");
    }
}
