package vn.songtu.clinic.application.assistant.out;

import java.util.List;
import java.util.Map;

/** Mô hình ngôn ngữ bên ngoài. Không biết gì về phòng khám; chỉ nhận lời dặn, câu chuyện và danh sách công cụ. */
public interface ChatModel {

    String name();

    /** Mỗi lượt hỏi mở một cuộc trao đổi riêng, vì mô hình có thể gọi công cụ nhiều vòng và cần giữ trạng thái giữa các vòng. */
    Conversation open(String instructions, List<Line> history, List<Tool> tools);

    /** Bỏ thời gian tạm nghỉ sau lần lỗi trước, dùng khi người quản trị bấm thử lại. */
    void retryNow();

    interface Conversation {

        /** @param results kết quả các công cụ mà bước trước yêu cầu; rỗng ở bước đầu
         *  @throws Unavailable khi mô hình không trả lời được */
        Step next(List<Result> results);
    }

    record Line(boolean fromUser, String text) { }

    record Tool(String name, String description, List<Param> params) { }

    /** Mọi tham số đều là chữ. {@code allowed} rỗng nghĩa là giá trị tự do. */
    record Param(String name, String description, List<String> allowed) { }

    record Call(String id, String name, Map<String, String> args) { }

    record Result(Call call, Object output) { }

    /** Hoặc có câu trả lời, hoặc yêu cầu gọi công cụ. */
    record Step(String text, List<Call> calls) { }

    /** Hết hạn mức, khóa sai, quá giờ, câu trả lời bị chặn. Thông báo dành cho chủ phòng khám, không chứa khóa. */
    final class Unavailable extends RuntimeException {
        private static final long serialVersionUID = 1L;
        public Unavailable(String reason) { super(reason); }
    }
}
