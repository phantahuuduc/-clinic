package vn.songtu.clinic.domain.review;

import java.time.Duration;
import java.time.Instant;

/** Hạn đánh giá (QT-21): viết trong 30 ngày sau khi khám xong, sửa trong 24 giờ sau khi viết. */
public final class ReviewWindow {

    private static final Duration WRITE = Duration.ofDays(30);
    private static final Duration EDIT = Duration.ofHours(24);

    private ReviewWindow() { }

    /** @param createdAt null nếu chưa viết */
    public static Instant closesAt(Instant completedAt, Instant createdAt) { return createdAt == null ? completedAt.plus(WRITE) : createdAt.plus(EDIT); }

    public static boolean isOpen(Instant completedAt, Instant createdAt, Instant now) { return now.isBefore(closesAt(completedAt, createdAt)); }
}
