package vn.songtu.clinic.domain.patient;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.shared.BusinessException;

class PatientFormTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    @Test
    @DisplayName("SDS 7.3: trẻ 71 tháng cần cân nặng, đủ 72 tháng thì không")
    void weightBoundary() {
        assertTrue(AgeRules.needsWeight(TODAY.minusMonths(71), TODAY));
        assertTrue(AgeRules.needsWeight(TODAY.minusMonths(72).plusDays(1), TODAY));
        assertFalse(AgeRules.needsWeight(TODAY.minusMonths(72), TODAY));
        assertEquals("71 tháng", AgeRules.label(TODAY.minusMonths(71), TODAY));
        assertEquals("6 tuổi", AgeRules.label(TODAY.minusMonths(72), TODAY));
    }

    @Test
    @DisplayName("QT-01: mốc 18 tuổi và 7 tuổi")
    void guardianBoundary() {
        assertTrue(AgeRules.needsGuardian(TODAY.minusYears(18).plusDays(1), TODAY));
        assertFalse(AgeRules.needsGuardian(TODAY.minusYears(18), TODAY));
        assertTrue(AgeRules.needsChildAssent(TODAY.minusYears(7), TODAY));
        assertFalse(AgeRules.needsChildAssent(TODAY.minusYears(7).plusDays(1), TODAY));
        assertFalse(AgeRules.needsChildAssent(TODAY.minusYears(30), TODAY));
    }

    @Test
    @DisplayName("QT-01: hồ sơ trẻ em thiếu người giám hộ thì bị từ chối")
    void childNeedsGuardian() {
        var form = new PatientForm("Trần Gia Bảo", TODAY.minusYears(5), Gender.MALE, null, null, null, null).normalised();
        var e = assertThrows(BusinessException.class, () -> form.check(TODAY, false));
        assertEquals(Set.of("guardianName"), e.fields().keySet());
    }

    @Test
    void reportsEveryBadField() {
        var form = new PatientForm("R2-D2 <b>", TODAY.plusDays(1), null, "123", "12", "x".repeat(201), null).normalised();
        var e = assertThrows(BusinessException.class, () -> form.check(TODAY, true));
        assertEquals(Set.of("fullName", "dob", "gender", "phone", "identityNo", "address", "guardianName"), e.fields().keySet());
    }

    @Test
    void acceptsAndNormalises() {
        var form = new PatientForm("  Nguyễn  Thu Hà ", LocalDate.of(1990, 2, 3), Gender.FEMALE, "+84905550118", "012345678901", " ", null).normalised();
        assertDoesNotThrow(() -> form.check(TODAY, true));
        assertEquals("Nguyễn Thu Hà", form.fullName());
        assertEquals("0905550118", form.phone());
        assertNull(form.address());
    }
}
