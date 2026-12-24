package vn.songtu.clinic.application.assistant;

import java.time.LocalDate;
import java.util.List;
import vn.songtu.clinic.application.assistant.AssistantTools.Found;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Card;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.CardKind;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Item;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Reply;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Source;
import vn.songtu.clinic.application.catalog.in.CatalogViews.Specialty;
import vn.songtu.clinic.application.shared.Actor;
import vn.songtu.clinic.application.shared.Role;
import vn.songtu.clinic.domain.assistant.Alarm;
import vn.songtu.clinic.domain.assistant.Question;
import vn.songtu.clinic.domain.clinic.ClinicSettings;

/** Trả lời bằng quy tắc: khi không có mô hình AI, khi AI hết hạn mức, hoặc khi câu của AI không qua được kiểm tra (TL-05). */
final class BuiltInAnswers {

    private final AssistantTools tools;

    BuiltInAnswers(AssistantTools tools) { this.tools = tools; }

    /** TL-03: câu cố định đã soát, không để mô hình tự viết. */
    static Reply alarm(Alarm alarm, String hotline) {
        Card call = new Card(CardKind.EMERGENCY, alarm == Alarm.EMERGENCY ? "Gọi cấp cứu ngay" : "Bạn không phải chịu một mình", List.of(
            new Item("Gọi 115", "Cấp cứu, miễn phí, 24/7", "tel:115", List.of()), new Item("Gọi phòng khám", "Trong giờ mở cửa", "tel:" + hotline, List.of())));
        String text = alarm == Alarm.EMERGENCY
            ? "Dấu hiệu bạn vừa kể có thể nguy hiểm. Hãy gọi 115 hoặc đưa người bệnh tới khoa cấp cứu gần nhất ngay, đừng chờ đặt lịch. Trong lúc chờ, để người bệnh nằm yên chỗ thoáng, có người ở cạnh, và không tự cho uống thêm thuốc."
            : "Mình rất lo khi đọc những lời này, và mừng là bạn đã nói ra. Nếu bạn có thể tự làm hại mình lúc này, hãy gọi 115 hoặc nhờ người thân ở cạnh bạn ngay. Có ai bạn tin tưởng mà bạn gọi được bây giờ không?";
        return new Reply(text, List.of(call), alarm == Alarm.EMERGENCY ? List.of("Không khẩn cấp, tôi muốn đặt lịch khám") : List.of(), Source.SAFETY);
    }

    Reply answer(Actor actor, String message, LocalDate today, ClinicSettings s) {
        Question q = Question.of(message, today);
        Specialty about = tools.hint(message).orElse(null);
        String doctor = tools.doctorIn(message).orElse(null);
        boolean staff = actor != null && actor.role() != Role.PATIENT;
        return switch (q.topic()) {
            case GREETING -> say(staff ? "Chào bạn. Mình xem nhanh được tình hình hôm nay, giờ trống và bảng giá." : "Chào bạn. Bạn cần khám gì, hay muốn hỏi về giá, giờ mở cửa, lịch hẹn của mình?");
            case THANKS -> say("Không có gì. Cần thêm gì bạn cứ nhắn nhé.");
            case OPENINGS -> openings(q, about, doctor);
            case DOCTORS -> doctor != null || q.from().equals(q.to()) ? openings(q, about, doctor) : found(tools.doctors(about, null), about == null ? "Đây là các bác sĩ đang khám tại phòng khám." : "Bác sĩ khám " + about.name() + " của phòng khám đây.", "Chưa tìm được bác sĩ phù hợp.");
            case PRICES -> found(tools.services(about), "Giá dưới đây chưa gồm xét nghiệm, siêu âm nếu bác sĩ chỉ định thêm. Bạn trả một lần tại quầy sau khi khám.", "Chưa có dịch vụ nào phù hợp.");
            case MY_APPOINTMENTS -> staff ? overview(actor) : found(tools.appointments(actor), actor == null ? "Bạn đăng nhập rồi mình mới xem được lịch hẹn." : "Lịch sắp tới của bạn đây.", "Bạn chưa có lịch hẹn nào sắp tới.");
            case CHANGE -> found(tools.appointments(actor), "Bạn tự đổi hoặc hủy được trước giờ khám " + s.rules().cancelHours() + " giờ, mỗi lịch đổi tối đa " + s.rules().maxReschedules()
                + " lần. Sát giờ hơn thì gọi " + s.info().hotline() + ".", "Bạn chưa có lịch hẹn nào để đổi. Lịch đặt qua điện thoại thì gọi " + s.info().hotline() + ".");
            case PREPARE -> say("Bạn mang căn cước và các kết quả, đơn thuốc cũ nếu có, đến trước giờ hẹn 10 đến 15 phút rồi đưa mã QR tại quầy. Trẻ dưới 6 tuổi cần người lớn đi cùng. Có làm xét nghiệm máu thì nên gọi " + s.info().hotline() + " hỏi trước có cần nhịn ăn không.");
            case HOURS -> say(s.info().name() + " ở " + s.info().address() + ". Mở cửa " + AssistantService.hours(s) + ". Hotline " + s.info().hotline() + ".");
            case RESULTS -> say("Kết quả khám, đơn thuốc và tệp xét nghiệm nằm trong mục Hồ sơ gia đình sau khi đăng nhập. Chỉ chủ tài khoản xem được, nên mình không đọc kết quả ở đây.");
            case INSURANCE -> say("Phòng khám chưa nhận thanh toán bằng thẻ BHYT. Bạn lấy biên lai tại quầy; nếu có bảo hiểm tư nhân, hỏi công ty bảo hiểm về giấy tờ cần nộp.");
            case PAYMENT -> say("Bạn trả một lần tại quầy sau khi khám, bằng tiền mặt hoặc chuyển khoản quét mã VietQR, và nhận biên lai ngay. Quầy chưa nhận quẹt thẻ.");
            case ACCOUNT -> say("Ở trang Đăng nhập có mục Quên mật khẩu: nhập email, bạn sẽ nhận liên kết đặt lại, dùng trong 15 phút. Không thấy thư thì xem mục thư rác hoặc gọi " + s.info().hotline() + ".");
            case NOT_HERE -> say("Phòng khám chưa có khoa này, bạn nên tới cơ sở chuyên khoa. Ở đây khám " + tools.specialtyNames() + ".");
            case MEDICAL -> medical(about, q);
            case TODAY -> staff ? overview(actor) : found(tools.appointments(actor), "Số thứ tự và số người phía trước hiện ngay trên thẻ hẹn sau khi bạn được tiếp đón.", "Bạn chưa có lịch hẹn nào hôm nay.");
            case REVENUE -> found(tools.revenue(actor, today.minusDays(29), today), "Số liệu 30 ngày gần nhất, tính theo lúc thu và hoàn tiền.", "Chỉ chủ phòng khám xem được doanh thu.");
            case OTHER -> about != null || doctor != null ? openings(q, about, doctor) : say("Mình chưa hiểu ý này. Mình giúp được việc tìm giờ khám, xem bác sĩ, giá và lịch hẹn. Việc khác bạn gọi " + s.info().hotline() + ".");
        };
    }

    private Reply openings(Question q, Specialty about, String doctor) {
        Found f = tools.openings(doctor == null ? about : null, doctor, q.from(), q.to(), q.period());
        if (doctor != null) return found(f, "Bác sĩ " + doctor + " còn các giờ này. Chọn một giờ để sang bước xác nhận.", "Bác sĩ " + doctor + " kín lịch hoặc không có ca trong khoảng này. Bạn thử ngày khác, hoặc để mình tìm bác sĩ khác cùng khoa.");
        return found(f, about == null ? "Các giờ gần nhất còn trống đây. Chọn một giờ để sang bước xác nhận." : "Trường hợp này bạn nên khám " + about.name() + ". Các giờ gần nhất còn trống đây, chọn một giờ để sang bước xác nhận.",
            "Khoảng thời gian này đã kín lịch. Bạn thử ngày khác hoặc buổi khác nhé.");
    }

    private Reply medical(Specialty about, Question q) {
        Found f = tools.openings(about, null, q.from(), q.to(), q.period());
        return new Reply("Mình không chẩn đoán hay chỉ thuốc được, vì cần bác sĩ khám trực tiếp mới an toàn. Bạn đặt lịch khám" + (about == null ? "" : " " + about.name()) + " sớm nhé. Nếu thấy khó thở, đau ngực, co giật hay lơ mơ thì gọi 115 ngay.",
            f.card() == null ? List.of() : List.of(f.card()), List.of(), Source.RULES);
    }

    private Reply overview(Actor actor) { return found(tools.overview(actor), "Tình hình lúc này theo từng phòng.", "Hôm nay chưa có ca hay khách nào."); }

    private static Reply found(Found f, String yes, String no) { return f.card() == null ? say(no) : new Reply(yes, List.of(f.card()), List.of(), Source.RULES); }

    private static Reply say(String text) { return new Reply(text, List.of(), List.of(), Source.RULES); }
}
