package vn.songtu.clinic.domain.assistant;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Đối chiếu câu trả lời của AI với dữ liệu thật: giờ và giá không có nguồn, hoặc liều thuốc, thì không được tới người dùng (TL-04). */
public final class Grounding {

    private static final Pattern TIME = Pattern.compile("(?<!\\d)([01]?\\d|2[0-3])\\s?(?::|h|giờ)\\s?([0-5]\\d)(?!\\d)");
    private static final Pattern MONEY = Pattern.compile("(?<![\\d.])(\\d{1,3}(?:[.,]\\d{3})+|\\d{4,9})\\s?(?:đ|₫|đồng|vnđ|vnd)(?!\\p{L})", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern THOUSANDS = Pattern.compile("(?<![\\d.])(\\d{2,4})\\s?(?:k|nghìn|ngàn)(?!\\p{L})", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DOSE = Pattern.compile("(?iu)\\d+([.,]\\d+)?\\s?(mg|mcg|ml|gram|viên|ống|giọt|gói)(?!\\p{L})(?!\\s+khám)");

    private Grounding() { }

    /** Giờ và số tiền có trong câu trả lời mà không có trong nguồn, đã đưa về một dạng. */
    public static Set<String> unsupported(String reply, String facts) {
        Set<String> claims = claims(reply);
        claims.removeAll(claims(facts));
        return claims;
    }

    public static boolean mentionsDose(String reply) { return DOSE.matcher(reply).find(); }

    private static Set<String> claims(String s) {
        Set<String> out = new LinkedHashSet<>();
        for (Matcher m = TIME.matcher(s); m.find(); ) out.add("%02d:%s".formatted(Integer.parseInt(m.group(1)), m.group(2)));
        for (Matcher m = MONEY.matcher(s); m.find(); ) out.add(m.group(1).replaceAll("[.,]", "") + "đ");
        for (Matcher m = THOUSANDS.matcher(s); m.find(); ) out.add(m.group(1) + "000đ");
        return out;
    }
}
