package vn.songtu.clinic.domain.shared;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** QT-24: mọi ngày giờ nghiệp vụ theo giờ Việt Nam. */
public final class VnTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private VnTime() { }

    public static LocalDateTime local(Instant at) { return LocalDateTime.ofInstant(at, ZONE); }
    public static LocalDate date(Instant at) { return local(at).toLocalDate(); }
    public static Instant at(LocalDate date, LocalTime time) { return date.atTime(time).atZone(ZONE).toInstant(); }
    public static Instant startOf(LocalDate date) { return at(date, LocalTime.MIDNIGHT); }
    public static String full(Instant at) { return FULL.format(local(at)); }
    public static String time(Instant at) { return TIME.format(local(at)); }
    public static String date(LocalDate date) { return DATE.format(date); }
}
