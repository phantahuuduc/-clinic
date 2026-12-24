package vn.songtu.clinic.domain.clinical;

import java.util.List;
import java.util.Optional;
import vn.songtu.clinic.domain.shared.Text;

/** QT-15b: so hoạt chất của thuốc với dị ứng đã khai, không phân biệt dấu, hoa thường. */
public final class AllergyCheck {

    private static final int MIN_LENGTH = 4;

    private AllergyCheck() { }

    /** Thuốc phối hợp ghi “Amoxicillin + Acid clavulanic”: chỉ cần một thành phần trùng là báo. Tên thuốc cũng được so vì người bệnh hay khai tên biệt dược. */
    public static Optional<String> match(DrugLine drug, List<String> allergies) {
        for (String allergy : allergies) {
            String known = Text.searchable(allergy);
            for (String part : (drug.ingredient() + "+" + drug.name()).split("[+/,;]")) {
                String candidate = Text.searchable(part);
                if (candidate.isEmpty() || known.isEmpty()) continue;
                boolean same = candidate.equals(known) || known.length() >= MIN_LENGTH && candidate.contains(known) || candidate.length() >= MIN_LENGTH && known.contains(candidate);
                if (same) return Optional.of(allergy);
            }
        }
        return Optional.empty();
    }
}
