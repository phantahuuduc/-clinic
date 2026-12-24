package vn.songtu.clinic.domain.clinical;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.shared.BusinessException;
import vn.songtu.clinic.domain.shared.Checks;

class ClinicalRulesTest {

    private static DrugLine drug(String name, String ingredient, double morning, double evening, int days, Integer quantity, String instruction) {
        return new DrugLine(null, name, ingredient, "500 mg", "viên", "Uống", morning, 0, 0, evening, days, quantity, instruction, null);
    }

    private static Set<String> errors(DrugLine d, boolean longTerm) {
        Checks c = new Checks();
        d.check(c, 0, longTerm);
        try {
            c.done();
            return Set.of();
        } catch (BusinessException e) {
            return e.fields().keySet();
        }
    }

    @Test
    @DisplayName("KB-04: số lượng tự tính làm tròn lên, bác sĩ sửa được")
    void quantity() {
        assertEquals(10, drug("A", "a", 1, 1, 5, null, null).finalQuantity());
        assertEquals(8, drug("A", "a", 0.5, 1, 5, null, null).finalQuantity());
        assertEquals(12, drug("A", "a", 1, 1, 5, 12, null).finalQuantity());
        assertEquals("Sáng 0,5 viên, tối 1 viên", drug("A", "a", 0.5, 1, 5, null, null).schedule());
        assertEquals("", drug("A", "a", 0, 0, 5, 3, "khi đau").schedule());
    }

    @Test
    @DisplayName("QT-15: tối đa 30 ngày; đến 90 ngày phải xác nhận kê dài ngày")
    void days() {
        assertEquals(Set.of(), errors(drug("A", "a", 1, 0, 30, null, null), false));
        assertEquals(Set.of("items[0].days"), errors(drug("A", "a", 1, 0, 31, null, null), false));
        assertEquals(Set.of(), errors(drug("A", "a", 1, 0, 90, null, null), true));
        assertEquals(Set.of("items[0].days"), errors(drug("A", "a", 1, 0, 91, null, null), true));
        assertEquals(Set.of("items[0].days"), errors(drug("A", "a", 1, 0, 0, null, null), true));
    }

    @Test
    @DisplayName("KB-04: thuốc dùng khi cần không có liều theo buổi nhưng phải ghi cách dùng và số lượng")
    void asNeeded() {
        assertEquals(Set.of(), errors(drug("Paracetamol", "Paracetamol", 0, 0, 3, 6, "Uống 1 viên khi sốt trên 38,5°C"), false));
        assertEquals(Set.of("items[0].dose", "items[0].quantity"), errors(drug("Paracetamol", "Paracetamol", 0, 0, 3, null, null), false));
        assertEquals(Set.of("items[0].dose"), errors(drug("A", "a", 0.3, 0, 3, 5, null), false));
    }

    @Test
    @DisplayName("QT-15b: trùng dị ứng trong thuốc phối hợp, khác dấu, hoặc khai theo tên biệt dược")
    void allergies() {
        DrugLine augmentin = drug("Augmentin", "Amoxicillin + Acid clavulanic", 1, 1, 5, null, null);
        assertEquals("amoxicillin", AllergyCheck.match(augmentin, List.of("Tôm", "amoxicillin")).orElseThrow());
        assertEquals("AUGMENTIN", AllergyCheck.match(augmentin, List.of("AUGMENTIN")).orElseThrow());
        assertTrue(AllergyCheck.match(augmentin, List.of("Paracetamol", "Phấn hoa")).isEmpty());
        assertTrue(AllergyCheck.match(drug("Vitamin C", "Acid ascorbic", 1, 0, 5, null, null), List.of("in")).isEmpty(), "chuỗi quá ngắn không được coi là trùng");
        assertTrue(AllergyCheck.match(augmentin, List.of()).isEmpty());
    }

    @Test
    @DisplayName("QT-15c: nhận dạng tệp theo nội dung")
    void files() {
        assertEquals(FileKind.PDF, FileKind.detect("%PDF-1.7".getBytes()).orElseThrow());
        assertEquals(FileKind.JPG, FileKind.detect(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}).orElseThrow());
        assertEquals(FileKind.PNG, FileKind.detect(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10}).orElseThrow());
        assertTrue(FileKind.detect("<html>".getBytes()).isEmpty());
        assertTrue(FileKind.detect(new byte[0]).isEmpty());
    }

    @Test
    @DisplayName("KB-02: sinh hiệu vô lý bị từ chối")
    void vitals() {
        Checks ok = new Checks();
        new Vitals(37.2, 80, 120, 80, 98, 18, 165.0).check(ok);
        Vitals.NONE.check(ok);
        assertDoesNotThrow(ok::done);
        Checks bad = new Checks();
        new Vitals(3.72, 80, 80, 120, 98, 18, 165.0).check(bad);
        assertEquals(Set.of("temperature", "systolic"), assertThrows(BusinessException.class, bad::done).fields().keySet());
        Checks half = new Checks();
        new Vitals(null, null, 120, null, null, null, null).check(half);
        assertThrows(BusinessException.class, half::done);
        assertTrue(OrderStatus.RESULT_LATER.isPerformed() && !OrderStatus.NOT_DONE.isPerformed());
    }
}
