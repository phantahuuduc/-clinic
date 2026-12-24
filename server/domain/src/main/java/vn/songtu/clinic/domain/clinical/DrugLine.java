package vn.songtu.clinic.domain.clinical;

import java.math.BigDecimal;
import java.math.RoundingMode;
import vn.songtu.clinic.domain.shared.Checks;

/** Một thuốc trong đơn. Liều là số đơn vị mỗi buổi, cho phép nửa hoặc một phần tư viên.
 *  @param quantity null thì tự tính
 *  @param allergyReason lý do kê dù trùng dị ứng (QT-15b) */
public record DrugLine(String medicineId, String name, String ingredient, String strength, String unit, String route, double morning, double noon,
                       double afternoon, double evening, int days, Integer quantity, String instruction, String allergyReason) {

    public static final int NORMAL_DAYS = 30;
    public static final int LONG_TERM_DAYS = 90;

    public double perDay() { return morning + noon + afternoon + evening; }

    /** KB-04: số lượng = làm tròn lên (tổng liều một ngày × số ngày). */
    public int suggestedQuantity() {
        return BigDecimal.valueOf(perDay()).multiply(BigDecimal.valueOf(days)).setScale(0, RoundingMode.CEILING).intValueExact();
    }

    public int finalQuantity() { return quantity == null ? suggestedQuantity() : quantity; }

    /** “Sáng 1 viên, tối 0,5 viên”. Rỗng nếu là thuốc dùng khi cần. */
    public String schedule() {
        StringBuilder b = new StringBuilder();
        String[] when = {"sáng", "trưa", "chiều", "tối"};
        double[] dose = {morning, noon, afternoon, evening};
        for (int i = 0; i < when.length; i++) {
            if (dose[i] > 0) b.append(b.isEmpty() ? "" : ", ").append(when[i]).append(' ').append(number(dose[i])).append(' ').append(unit);
        }
        return b.isEmpty() ? "" : Character.toUpperCase(b.charAt(0)) + b.substring(1);
    }

    private static String number(double v) { return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString().replace('.', ','); }

    public void check(Checks c, int index, boolean longTerm) {
        String at = "items[" + index + "].";
        c.text(name, at + "name", "Tên thuốc", 120).text(ingredient, at + "ingredient", "Hoạt chất", 200).text(strength, at + "strength", "Hàm lượng", 60)
            .text(unit, at + "unit", "Đơn vị", 20).text(route, at + "route", "Đường dùng", 40).optional(instruction, at + "instruction", "Cách dùng", 300)
            .optional(allergyReason, at + "allergyReason", "Lý do", 300);
        for (double dose : new double[] {morning, noon, afternoon, evening}) {
            c.that(dose >= 0 && dose <= 100 && dose * 4 == Math.rint(dose * 4), at + "dose", "Liều mỗi buổi là bội số của 0,25.");
        }
        c.that(perDay() > 0 || instruction != null && !instruction.isBlank(), at + "dose", "Nhập liều theo buổi, hoặc ghi rõ cách dùng khi cần.")
            .that(days >= 1 && days <= LONG_TERM_DAYS, at + "days", "Số ngày từ 1 đến " + LONG_TERM_DAYS + ".")
            .that(days <= NORMAL_DAYS || longTerm, at + "days", "Quá " + NORMAL_DAYS + " ngày phải xác nhận bệnh thuộc danh mục kê dài ngày.");
        boolean calculable = days >= 1 && days <= LONG_TERM_DAYS && perDay() >= 0 && perDay() <= 400;
        c.that(!calculable || finalQuantity() > 0 && finalQuantity() <= 9999, at + "quantity", "Số lượng phải lớn hơn 0.");
    }
}
