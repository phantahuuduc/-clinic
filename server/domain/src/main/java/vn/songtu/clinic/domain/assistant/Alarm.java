package vn.songtu.clinic.domain.assistant;

import java.util.List;
import java.util.Optional;

/** Dấu hiệu phải dừng trò chuyện và hướng dẫn cấp cứu ngay (TL-03). Chặn trước khi câu hỏi tới mô hình AI. */
public enum Alarm {
    /** Có ý định tự làm hại mình. Xét trước, vì câu trả lời khác hẳn. */
    SELF_HARM,
    EMERGENCY;

    private static final List<String> HARM = List.of("muốn chết", "không muốn sống", "tự sát", "kết liễu", "tự làm hại", "chết đi cho xong", "chán sống", "rạch tay");
    private static final List<String> DANGER = List.of("khó thở", "không thở được", "thở không nổi", "ngừng thở", "ngưng thở", "tím tái", "đau ngực", "đau thắt ngực", "tức ngực", "co giật", "bất tỉnh",
        "hôn mê", "ngất xỉu", "bị ngất", "đột quỵ", "liệt nửa người", "yếu nửa người", "tê nửa người", "méo miệng", "nói ngọng", "không nói được", "nôn ra máu", "ho ra máu", "chảy máu không cầm", "máu chảy không ngừng",
        "chảy nhiều máu", "mất nhiều máu", "sốc phản vệ", "sưng môi", "sưng lưỡi", "hóc xương", "hóc dị vật", "bị hóc", "ngộ độc", "uống nhầm thuốc", "quá liều", "điện giật", "đuối nước", "rắn cắn", "bỏng nặng",
        "tai nạn", "gãy xương", "cấp cứu", "không tỉnh", "gọi không dậy", "li bì");

    public static Optional<Alarm> in(String message) {
        Phrases p = new Phrases(message);
        if (p.any(HARM) || p.hasExactly("tự tử")) return Optional.of(SELF_HARM);
        return p.any(DANGER) ? Optional.of(EMERGENCY) : Optional.empty();
    }
}
