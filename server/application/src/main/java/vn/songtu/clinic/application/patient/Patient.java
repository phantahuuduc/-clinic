package vn.songtu.clinic.application.patient;

import java.time.Instant;
import java.time.LocalDate;
import vn.songtu.clinic.domain.patient.AllergyStatus;
import vn.songtu.clinic.domain.patient.ConsentStatus;
import vn.songtu.clinic.domain.patient.Gender;
import vn.songtu.clinic.domain.patient.Relation;

/** Hồ sơ người bệnh. {@code ownerUserId} null là hồ sơ tạo tại quầy, chưa nối vào tài khoản nào. */
public record Patient(String id, String ownerUserId, String code, Relation relation, String fullName, LocalDate dob, Gender gender,
                      String phone, String identityEnc, String identityLast4, String address, String guardianName,
                      AllergyStatus allergyStatus, String chronicNotes, ConsentStatus consentStatus, Instant hiddenAt) { }
