package vn.songtu.clinic.application.patient.out;

/** Mã hóa trường nhạy cảm khi lưu (SDS mục 5). */
public interface FieldCipher {

    String encrypt(String plain);

    String decrypt(String cipher);
}
