package vn.songtu.clinic.application.assistant.in;

import java.util.List;
import vn.songtu.clinic.application.shared.Actor;

/** Trợ lý trò chuyện (TL-01…05). Chỉ tra cứu và dẫn tới đúng trang; không tự đặt, đổi hay hủy thay người dùng. */
public interface AssistantUseCases {

    record Message(boolean mine, String text) { }

    enum CardKind { EMERGENCY, OPENINGS, DOCTORS, SERVICES, APPOINTMENTS, LOGIN, STATS }

    /** Thẻ do máy chủ dựng từ dữ liệu thật, mô hình AI không chạm vào được. */
    record Card(CardKind kind, String title, List<Item> items) { }

    /** @param link đường dẫn trong web, hoặc {@code tel:}; null nếu chỉ để đọc */
    record Item(String title, String note, String link, List<Chip> chips) { }

    record Chip(String label, String link) { }

    /** AI: do mô hình viết. RULES: bộ quy tắc dựng sẵn. SAFETY: hướng dẫn an toàn, không qua mô hình. */
    enum Source { AI, RULES, SAFETY }

    record Reply(String text, List<Card> cards, List<String> suggestions, Source source) { }

    record ModelStatus(String model, boolean working, String problem) { }

    /** @param actor null nếu chưa đăng nhập
     *  @param messages cả cuộc trò chuyện, câu mới nhất ở cuối; máy chủ không lưu lại */
    Reply chat(Actor actor, String ip, List<Message> messages);

    /** Chủ phòng khám thử kết nối tới từng mô hình đã cấu hình. */
    List<ModelStatus> check(Actor actor);
}
