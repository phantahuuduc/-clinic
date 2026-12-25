package vn.songtu.clinic.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.domain.clinic.ClinicSettings;

/** V9 chạy trên cơ sở dữ liệu đã lưu cấu hình từ trước, thứ mà lượt tạo bảng mới không gặp. */
class RenameIT {

    private World w;

    @BeforeEach
    void start() { w = new World(); }

    @Test
    @DisplayName("V9: cấu hình còn tên cũ thì đổi sang tên mới, phần khác giữ nguyên")
    void renames() throws IOException {
        w.shared.save(ClinicSettings.defaults(), w.clock.instant());
        w.db.sql("UPDATE settings SET value = REPLACE(REPLACE(REPLACE(value, 'Phòng khám tư nhân', 'Phòng khám Song Tử'), "
            + "'PHONG KHAM TU NHAN', 'PHONG KHAM SONG TU'), 'lienhe@phongkham.example', 'lienhe@songtu.example')").update();
        assertEquals("Phòng khám Song Tử", w.shared.load().info().name());
        migrate();
        assertEquals(ClinicSettings.defaults(), w.shared.load());
    }

    @Test
    @DisplayName("V9: tên do chủ phòng khám tự đặt thì không đụng tới")
    void keepsOwnName() throws IOException {
        w.shared.save(ClinicSettings.defaults(), w.clock.instant());
        w.db.sql("UPDATE settings SET value = REPLACE(value, 'Phòng khám tư nhân', 'Phòng khám Minh Tâm')").update();
        migrate();
        assertEquals("Phòng khám Minh Tâm", w.shared.load().info().name());
    }

    private void migrate() throws IOException {
        try (var in = RenameIT.class.getResourceAsStream("/db/migration/V9__doi_ten_phong_kham.sql")) {
            w.db.sql(new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^--.*$|;\\s*$", "")).update();
        }
    }
}
