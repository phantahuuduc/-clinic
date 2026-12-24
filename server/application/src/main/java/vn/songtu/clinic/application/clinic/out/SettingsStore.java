package vn.songtu.clinic.application.clinic.out;

import java.time.Instant;
import vn.songtu.clinic.domain.clinic.ClinicSettings;

public interface SettingsStore {

    /** Chưa ai đổi thì trả về giá trị mặc định. */
    ClinicSettings load();

    void save(ClinicSettings settings, Instant now);
}
