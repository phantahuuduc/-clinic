package vn.songtu.clinic.domain.clinical;

import vn.songtu.clinic.domain.shared.Checks;

/** Sinh hiệu. Ô nào không đo thì để trống; ô đã nhập phải nằm trong khoảng một người sống có thể có. */
public record Vitals(Double temperature, Integer pulse, Integer systolic, Integer diastolic, Integer spo2, Integer respiration, Double heightCm) {

    public static final Vitals NONE = new Vitals(null, null, null, null, null, null, null);

    public void check(Checks c) {
        range(c, temperature, 30, 45, "temperature", "Nhiệt độ");
        range(c, pulse, 20, 300, "pulse", "Mạch");
        range(c, systolic, 40, 300, "systolic", "Huyết áp tâm thu");
        range(c, diastolic, 20, 200, "diastolic", "Huyết áp tâm trương");
        range(c, spo2, 30, 100, "spo2", "SpO₂");
        range(c, respiration, 4, 120, "respiration", "Nhịp thở");
        range(c, heightCm, 20, 260, "heightCm", "Chiều cao");
        c.that((systolic == null) == (diastolic == null), "diastolic", "Nhập đủ hai số huyết áp.");
        c.that(systolic == null || diastolic == null || systolic > diastolic, "systolic", "Huyết áp tâm thu phải lớn hơn tâm trương.");
    }

    private static void range(Checks c, Number v, double min, double max, String field, String label) {
        c.that(v == null || v.doubleValue() >= min && v.doubleValue() <= max, field, label + " ngoài khoảng " + (int) min + "–" + (int) max + ".");
    }
}
