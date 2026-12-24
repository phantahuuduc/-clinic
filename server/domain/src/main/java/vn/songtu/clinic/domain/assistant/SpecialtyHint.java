package vn.songtu.clinic.domain.assistant;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import vn.songtu.clinic.domain.shared.Text;

/** Từ lời kể gợi ý chuyên khoa nên đặt. Chỉ để chọn đúng phòng, không phải chẩn đoán. */
public final class SpecialtyHint {

    /** @param about mô tả ngắn trong danh mục, các ý cách nhau bằng dấu phẩy */
    public record Specialty(String id, String name, String about) { }

    /** Từ thường gặp trong lời kể, xếp theo thứ tự xét. Trẻ em luôn vào khoa Nhi dù triệu chứng gì. */
    private static final List<Map.Entry<String, List<String>>> WORDS = List.of(
        Map.entry("nhi", List.of("bé", "trẻ", "em bé", "con tôi", "con mình", "con em", "cháu", "nhi", "sơ sinh", "biếng ăn", "tháng tuổi")),
        Map.entry("tai mui hong", List.of("tai mũi họng", "viêm họng", "đau họng", "rát họng", "viêm xoang", "xoang", "ù tai", "đau tai", "nghẹt mũi", "sổ mũi", "chảy mũi", "khàn tiếng", "amidan", "viêm mũi")),
        Map.entry("da lieu", List.of("da liễu", "mụn", "nổi mẩn", "mẩn đỏ", "ngứa", "nấm", "rụng tóc", "chàm", "vảy nến", "mề đay", "nổi ban", "nám", "zona")),
        Map.entry("noi", List.of("nội", "sốt", "ho", "đau bụng", "dạ dày", "huyết áp", "đường huyết", "tiểu đường", "mệt mỏi", "chóng mặt", "đau đầu", "mất ngủ", "tổng quát", "tiêu chảy", "đầy hơi", "ợ chua", "mỡ máu", "đau lưng", "đau khớp", "đau vai", "tê tay", "khó tiêu", "sụt cân")));

    private SpecialtyHint() { }

    /** Tên gọi của bác sĩ được nhắc trong câu, ví dụ “bác Vinh”, “bs Minh Châu”. */
    public static Optional<String> doctor(String message, List<String> fullNames) {
        Phrases p = new Phrases(message);
        return fullNames.stream().filter(n -> {
            String[] w = n.toLowerCase(java.util.Locale.ROOT).split(" ");
            String given = w[w.length - 1];
            return p.any("bác " + given, "bs " + given, "bác sĩ " + given, "bác sỹ " + given) || w.length > 1 && p.has(w[w.length - 2] + " " + given);
        }).findFirst();
    }

    public static Optional<Specialty> of(String message, List<Specialty> known) {
        Phrases p = new Phrases(message);
        Optional<Specialty> named = known.stream().filter(s -> s.name().contains(" ") && p.has(s.name().toLowerCase(java.util.Locale.ROOT))).findFirst();
        if (named.isPresent()) return named;
        for (var e : WORDS) {
            if (!p.any(e.getValue())) continue;
            Optional<Specialty> hit = known.stream().filter(s -> (" " + Text.searchable(s.name()) + " ").contains(" " + e.getKey() + " ")).findFirst();
            if (hit.isPresent()) return hit;
        }
        return known.stream().filter(s -> s.about() != null && p.any(Arrays.stream(s.about().toLowerCase(java.util.Locale.ROOT).split(",")).map(String::strip).filter(x -> !x.isEmpty()).toList())).findFirst();
    }
}
