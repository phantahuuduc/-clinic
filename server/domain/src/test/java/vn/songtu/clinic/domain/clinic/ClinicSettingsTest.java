package vn.songtu.clinic.domain.clinic;

import static org.junit.jupiter.api.Assertions.*;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.clinic.ClinicSettings.Hours;
import vn.songtu.clinic.domain.clinic.ClinicSettings.Info;
import vn.songtu.clinic.domain.clinic.ClinicSettings.Rules;
import vn.songtu.clinic.domain.shared.BusinessException;

class ClinicSettingsTest {

    @Test
    @DisplayName("QT-A2: giá trị mặc định khớp các số in đậm trong SRS mục 4")
    void defaultsMatchTheSrs() {
        ClinicSettings s = ClinicSettings.defaults();
        assertDoesNotThrow(s::check);
        assertEquals(new Rules(true, 2, 30, 3, 2, 2, 2, 2, 4, 15, 60, 3, 10), s.rules());
        assertFalse(s.openingHours().containsKey(DayOfWeek.SUNDAY));
        assertEquals(new Hours(LocalTime.of(7, 30), LocalTime.of(20, 0)), s.openingHours().get(DayOfWeek.SATURDAY));
    }

    @Test
    @DisplayName("QT-A2: cấu hình sai bị từ chối và chỉ rõ từng ô")
    void rejectsNonsense() {
        var bad = new ClinicSettings(new Info("", "a", "1", "x", "12", "?", "b", "1"),
            Map.of(DayOfWeek.MONDAY, new Hours(LocalTime.of(20, 0), LocalTime.of(8, 0))), new Rules(true, 2, 0, 3, 2, 2, 2, 2, 4, 15, 60, 0, 10));
        var e = assertThrows(BusinessException.class, bad::check);
        assertEquals(Set.of("info.name", "info.email", "info.bankBin", "info.bankAccount", "openingHours.MONDAY", "rules.maxAheadDays", "rules.maxCalls"), e.fields().keySet());
    }
}
