package vn.songtu.clinic.domain.assistant;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Hiểu câu hỏi bằng quy tắc, dùng khi mô hình AI không trả lời được (TL-05). */
public record Question(Topic topic, LocalDate from, LocalDate to, Period period) {

    public enum Topic { GREETING, OPENINGS, DOCTORS, PRICES, MY_APPOINTMENTS, CHANGE, PREPARE, HOURS, RESULTS, INSURANCE, PAYMENT, ACCOUNT, NOT_HERE, MEDICAL, TODAY, REVENUE, THANKS, OTHER }

    public enum Period {
        MORNING(LocalTime.MIN, LocalTime.of(12, 0)), AFTERNOON(LocalTime.of(12, 0), LocalTime.of(17, 30)), EVENING(LocalTime.of(17, 30), LocalTime.MAX), ANY(LocalTime.MIN, LocalTime.MAX);

        private final LocalTime from;
        private final LocalTime until;

        Period(LocalTime from, LocalTime until) { this.from = from; this.until = until; }

        public boolean contains(LocalTime t) { return !t.isBefore(from) && t.isBefore(until); }
    }

    private static final int WEEK = 7;
    private static final Map<String, DayOfWeek> DAYS = Map.of("thứ hai", DayOfWeek.MONDAY, "thứ ba", DayOfWeek.TUESDAY, "thứ tư", DayOfWeek.WEDNESDAY, "thứ năm", DayOfWeek.THURSDAY,
        "thứ sáu", DayOfWeek.FRIDAY, "thứ bảy", DayOfWeek.SATURDAY, "chủ nhật", DayOfWeek.SUNDAY);
    private static final Pattern NUMBER_DAY = Pattern.compile("(?:thứ|thu|t)\\s?([2-7])(?!\\d)");
    private static final Pattern DATE = Pattern.compile("(?<!\\d)([0-3]?\\d)[/-]([01]?\\d)(?:[/-](\\d{4}))?(?!\\d)");

    /** Xếp theo thứ tự xét: ý cụ thể đứng trước ý chung. */
    private static final List<Map.Entry<Topic, List<String>>> WORDS = List.of(
        Map.entry(Topic.REVENUE, List.of("doanh thu", "thực thu", "thu được bao nhiêu")),
        Map.entry(Topic.TODAY, List.of("đang chờ", "bao nhiêu khách", "hàng đợi", "tình hình hôm nay")),
        Map.entry(Topic.CHANGE, List.of("đổi lịch", "đổi giờ", "hủy lịch", "huỷ lịch", "hủy hẹn", "dời lịch", "hoãn")),
        Map.entry(Topic.MY_APPOINTMENTS, List.of("lịch của tôi", "lịch hẹn của tôi", "lịch hẹn của mình", "lịch của mình", "tôi có lịch", "tới lượt", "đến lượt", "số thứ tự", "tái khám khi nào", "lịch hẹn sắp tới")),
        Map.entry(Topic.INSURANCE, List.of("bảo hiểm", "bhyt")),
        Map.entry(Topic.NOT_HERE, List.of("đau răng", "nhổ răng", "nha khoa", "sâu răng", "đau mắt", "khám mắt", "khám thai", "phụ khoa", "sản khoa", "phẫu thuật", "tâm lý", "tiêm vắc xin", "tiêm chủng")),
        Map.entry(Topic.ACCOUNT, List.of("mật khẩu", "đăng nhập", "đăng ký tài khoản", "tạo tài khoản", "không nhận được mã")),
        Map.entry(Topic.PAYMENT, List.of("trả thẻ", "quẹt thẻ", "chuyển khoản", "thanh toán", "tiền mặt", "trả góp", "biên lai", "hóa đơn")),
        Map.entry(Topic.RESULTS, List.of("kết quả", "đơn thuốc", "toa thuốc", "bệnh án")),
        Map.entry(Topic.MEDICAL, List.of("uống thuốc gì", "liều", "mấy viên", "uống gì", "thuốc gì", "có phải bị", "bị bệnh gì", "chẩn đoán", "có nguy hiểm không", "có sao không")),
        Map.entry(Topic.PREPARE, List.of("chuẩn bị", "mang theo", "mang gì", "nhịn ăn", "giấy tờ", "đến trước")),
        Map.entry(Topic.PRICES, List.of("giá", "bao nhiêu tiền", "chi phí", "phí khám", "tốn bao nhiêu", "gói khám", "dịch vụ")),
        Map.entry(Topic.HOURS, List.of("mở cửa", "đóng cửa", "giờ làm việc", "địa chỉ", "ở đâu", "đường nào", "hotline", "số điện thoại", "liên hệ", "chủ nhật có", "làm việc", "cn có")),
        Map.entry(Topic.OPENINGS, List.of("đặt lịch", "đặt khám", "đặt hẹn", "đăng ký khám", "lịch trống", "giờ trống", "còn chỗ", "còn lịch", "còn giờ", "khám lúc nào", "muốn khám", "cần khám", "đi khám", "rảnh")),
        Map.entry(Topic.DOCTORS, List.of("bác sĩ", "bs")),
        Map.entry(Topic.THANKS, List.of("cảm ơn", "cám ơn", "thank", "thanks", "tạm biệt")),
        Map.entry(Topic.GREETING, List.of("xin chào", "chào", "hello", "hi", "alo")));

    public static Question of(String message, LocalDate today) {
        Phrases p = new Phrases(message);
        LocalDate day = day(p, today);
        Period period = p.any("sáng", "buổi sáng") ? Period.MORNING : p.any("chiều", "buổi chiều") ? Period.AFTERNOON : p.any("tối", "buổi tối", "sau giờ làm") ? Period.EVENING : Period.ANY;
        Topic topic = WORDS.stream().filter(e -> p.any(e.getValue())).map(Map.Entry::getKey).findFirst().orElse(day != null || period != Period.ANY ? Topic.OPENINGS : Topic.OTHER);
        if (day != null) return new Question(topic, day, day, period);
        if (p.has("cuối tuần")) return new Question(topic, next(today, DayOfWeek.SATURDAY), next(today, DayOfWeek.SATURDAY).plusDays(1), period);
        if (p.any("tuần sau", "tuần tới")) {
            LocalDate monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
            return new Question(topic, monday, monday.plusDays(WEEK - 1L), period);
        }
        return new Question(topic, today, today.plusDays(WEEK), period);
    }

    private static LocalDate day(Phrases p, LocalDate today) {
        Matcher m = DATE.matcher(p.text());
        if (m.find()) {
            try {
                LocalDate d = LocalDate.of(m.group(3) == null ? today.getYear() : Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
                return m.group(3) == null && d.isBefore(today) ? d.plusYears(1) : d;
            } catch (DateTimeException notADate) {
                return null;
            }
        }
        if (p.any("hôm nay", "bây giờ", "chiều nay", "tối nay", "sáng nay")) return today;
        if (p.any("ngày kia", "ngày mốt")) return today.plusDays(2);
        if (p.any("ngày mai", "sáng mai", "chiều mai", "tối mai", "mai")) return today.plusDays(1);
        LocalDate base = p.any("tuần sau", "tuần tới") ? today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)) : today;
        for (var e : DAYS.entrySet()) if (p.has(e.getKey())) return next(base, e.getValue());
        Matcher n = NUMBER_DAY.matcher(p.text());
        return n.find() ? next(base, DayOfWeek.of(Integer.parseInt(n.group(1)) - 1)) : null;
    }

    private static LocalDate next(LocalDate from, DayOfWeek day) { return from.with(TemporalAdjusters.nextOrSame(day)); }
}
