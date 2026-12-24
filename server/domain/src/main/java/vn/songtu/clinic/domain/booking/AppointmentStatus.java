package vn.songtu.clinic.domain.booking;

import java.util.Map;
import java.util.Set;

/** Vòng đời lịch hẹn (SRS 3.2). Mọi lần đổi trạng thái đều phải hỏi {@link #canBecome}. */
public enum AppointmentStatus {

    PENDING("Chờ xác nhận"), CONFIRMED("Đã xác nhận"), CHECKED_IN("Đã tiếp đón"), IN_PROGRESS("Đang khám"),
    COMPLETED("Hoàn tất"), CANCELLED("Đã hủy"), NO_SHOW("Vắng mặt");

    private static final Map<AppointmentStatus, Set<AppointmentStatus>> NEXT = Map.of(
        PENDING, Set.of(CONFIRMED, CANCELLED),
        CONFIRMED, Set.of(CHECKED_IN, CANCELLED, NO_SHOW),
        CHECKED_IN, Set.of(IN_PROGRESS, CANCELLED),
        IN_PROGRESS, Set.of(COMPLETED));

    public final String label;

    AppointmentStatus(String label) { this.label = label; }

    public boolean canBecome(AppointmentStatus next) { return NEXT.getOrDefault(this, Set.of()).contains(next); }

    public boolean isFinal() { return !NEXT.containsKey(this); }

    /** Còn trước quầy tiếp đón: đổi giờ, hủy được. */
    public boolean isUpcoming() { return this == PENDING || this == CONFIRMED; }
}
