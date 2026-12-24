package vn.songtu.clinic.domain.shared;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SharedTest {

    @Test
    @DisplayName("Tìm kiếm bỏ được dấu tiếng Việt, kể cả chữ đ")
    void searchable() {
        assertEquals("do thi anh duong", Text.searchable("  Đỗ  Thị Ánh Dương "));
        assertEquals("", Text.searchable(null));
    }

    @Test
    void phoneIsNormalised() {
        assertEquals("0905550118", Text.phone("+84 905.550.118"));
        assertEquals("0905550118", Text.phone("84905550118"));
        assertEquals("0905550118", Text.phone("0905 550 118"));
        assertNull(Text.phone("905550118"));
        assertNull(Text.phone("abc"));
        assertNull(Text.phone(null));
    }

    @Test
    void emailIsNormalised() {
        assertEquals("ha@example.com", Text.email(" Ha@Example.com "));
        assertNull(Text.email("ha@example"));
        assertNull(Text.email("a b@example.com"));
        assertNull(Text.email(null));
    }

    @Test
    void shortNameHidesFamilyName() {
        assertEquals("Hà N.", Text.shortName("Nguyễn Thu Hà"));
        assertEquals("Hà", Text.shortName("Hà"));
    }

    @Test
    void cleanOrNull() {
        assertNull(Text.cleanOrNull("   "));
        assertEquals("a b", Text.cleanOrNull(" a   b "));
    }

    @Test
    @DisplayName("Định danh dài 13 ký tự, không trùng, tăng dần")
    void ids() {
        Set<String> seen = new HashSet<>();
        String previous = "";
        for (int i = 0; i < 20_000; i++) {
            String id = Ids.next();
            assertEquals(13, id.length());
            assertTrue(id.compareTo(previous) > 0);
            assertTrue(seen.add(id));
            previous = id;
        }
    }

    @Test
    @DisplayName("QT-24: 23:59 giờ Việt Nam vẫn thuộc ngày hôm đó")
    void vnTime() {
        Instant lateNight = VnTime.at(LocalDate.of(2026, 12, 31), LocalTime.of(23, 59));
        assertEquals(Instant.parse("2026-12-31T16:59:00Z"), lateNight);
        assertEquals(LocalDate.of(2026, 12, 31), VnTime.date(lateNight));
        assertEquals(LocalDate.of(2027, 1, 1), VnTime.date(lateNight.plusSeconds(60)));
        assertEquals("23:59 ngày 31/12/2026", VnTime.full(lateNight));
        assertEquals("23:59", VnTime.time(lateNight));
    }

    @Test
    @DisplayName("Mọi lỗi nhập liệu được báo cùng lúc")
    void checksCollectEverything() {
        BusinessException e = assertThrows(BusinessException.class, () ->
            new Checks().text(" ", "name", "Họ tên", 10).optional("x".repeat(6), "note", "Ghi chú", 5).that(true, "ok", "").done());
        assertEquals(BusinessException.Kind.INVALID, e.kind());
        assertEquals(Set.of("name", "note"), e.fields().keySet());
        assertEquals("Họ tên không được để trống.", e.getMessage());
        assertDoesNotThrow(() -> new Checks().text("a", "name", "Họ tên", 10).done());
    }

    @Test
    void exceptionFactories() {
        assertEquals("NOT_FOUND", BusinessException.notFound("lịch hẹn").code());
        assertEquals(BusinessException.Kind.FORBIDDEN, BusinessException.forbidden("x").kind());
        assertEquals(BusinessException.Kind.CONFLICT, BusinessException.conflict("A", "b").kind());
        assertEquals(1, BusinessException.conflict("A", "b", java.util.Map.of("k", 1)).data().size());
        assertEquals("C", BusinessException.of(BusinessException.Kind.LOCKED, "C", "d").code());
        assertEquals("E", BusinessException.invalid("E", "f").code());
    }
}
