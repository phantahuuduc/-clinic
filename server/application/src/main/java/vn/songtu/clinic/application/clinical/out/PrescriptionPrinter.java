package vn.songtu.clinic.application.clinical.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.domain.clinic.ClinicSettings;
import vn.songtu.clinic.domain.clinical.DrugLine;

public interface PrescriptionPrinter {

    /** @param weightKg và companion chỉ có với trẻ dưới 72 tháng */
    record Sheet(ClinicSettings.Info clinic, String code, Instant issuedAt, String patientName, String patientCode, String age, String gender, String identityNo,
                 String address, String phone, Double weightKg, String companion, String diagnosis, List<DrugLine> items, String note, String advice,
                 LocalDate followUp, String doctorTitle, String doctorName, String licenseNo, boolean replaced) { }

    byte[] print(Sheet sheet);
}
