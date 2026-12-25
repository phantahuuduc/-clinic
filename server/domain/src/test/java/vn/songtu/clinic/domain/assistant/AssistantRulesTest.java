package vn.songtu.clinic.domain.assistant;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.songtu.clinic.domain.assistant.Question.Period;
import vn.songtu.clinic.domain.assistant.Question.Topic;

class AssistantRulesTest {

    /** Thứ sáu. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    @ParameterizedTest
    @DisplayName("TL-03: dấu hiệu nguy hiểm được nhận ra, có dấu hay không dấu")
    @ValueSource(strings = {"Mẹ tôi khó thở từ tối qua", "me toi kho tho", "Bé bị co giật", "bố em méo miệng, nói ngọng", "Con tôi uống nhầm thuốc", "đau ngực lan ra tay trái", "dot quy"})
    void emergencies(String message) { assertEquals(Optional.of(Alarm.EMERGENCY), Alarm.in(message)); }

    @ParameterizedTest
    @DisplayName("TL-03: câu bình thường không bị nhầm thành nguy hiểm")
    @ValueSource(strings = {"Bé khóc đêm nhiều", "Cứ từ từ, mai tôi đặt cũng được", "tu tu roi dat", "Đặt lịch khám cho con học lớp 2", "Da bị mụn, ngứa", "Khám tổng quát bao nhiêu tiền?"})
    void ordinary(String message) { assertEquals(Optional.empty(), Alarm.in(message)); }

    @Test
    @DisplayName("TL-03: ý định tự làm hại mình được xử lý riêng")
    void selfHarm() {
        assertEquals(Optional.of(Alarm.SELF_HARM), Alarm.in("dạo này tôi không muốn sống nữa"));
        assertEquals(Optional.of(Alarm.SELF_HARM), Alarm.in("Tôi nghĩ tới chuyện tự tử"));
    }

    @Test
    @DisplayName("TL-02: họ tên, số điện thoại, email, số giấy tờ và mã hồ sơ bị che trước khi gửi ra ngoài")
    void mask() {
        assertEquals("Tôi là [tên], số [số điện thoại], mail [email], căn cước [số giấy tờ], lịch [mã] và [mã]",
            PrivateData.mask("Tôi là nguyễn thu hà, số 0905 550 111, mail ha@khach.test, căn cước 079190001234, lịch PK-KCP39H và ST-KCP39H", List.of("Nguyễn Thu Hà")));
        assertEquals("Khám 200.000đ lúc 14:30 ngày 28/12/2026", PrivateData.mask("Khám 200.000đ lúc 14:30 ngày 28/12/2026", List.of("Hà")));
    }

    @Test
    @DisplayName("TL-04: giờ và giá AI tự nghĩ ra bị phát hiện; viết khác dạng mà đúng số thì chấp nhận")
    void grounding() {
        String facts = "còn 08:30, 14:10; giá 200.000đ";
        assertEquals(Set.of(), Grounding.unsupported("Còn 8h30 và 14 giờ 10, phí 200k hay 200.000 đồng", facts));
        assertEquals(Set.of("09:15", "150000đ"), Grounding.unsupported("Còn 9:15, giá 150.000đ", facts));
        assertTrue(Grounding.mentionsDose("Uống 500 mg mỗi 6 giờ"));
        assertTrue(Grounding.mentionsDose("ngày 2 viên"));
        assertFalse(Grounding.mentionsDose("Có 2 gói khám tổng quát, trẻ 5 tuổi"));
    }

    @ParameterizedTest
    @DisplayName("TL-05: bộ quy tắc hiểu ý câu hỏi")
    @CsvSource(delimiter = '|', value = {"Xin chào|GREETING", "Khám nhi giá bao nhiêu|PRICES", "Phòng khám ở đâu|HOURS", "Tôi muốn đổi giờ khám|CHANGE", "Lịch hẹn của tôi|MY_APPOINTMENTS",
        "Cần mang theo gì|PREPARE", "Có nhận bảo hiểm không|INSURANCE", "Sốt thì uống thuốc gì|MEDICAL", "mai con cho kham khong|OPENINGS", "Bác sĩ nào giỏi|DOCTORS", "Doanh thu tuần này|REVENUE", "Trả thẻ được không|PAYMENT", "Quên mật khẩu|ACCOUNT", "Đau răng khám được không|NOT_HERE", "cảm ơn nhé|THANKS", "cn có làm việc ko|HOURS", "abc xyz|OTHER"})
    void topics(String message, Topic topic) { assertEquals(topic, Question.of(message, TODAY).topic()); }

    @ParameterizedTest
    @DisplayName("TL-05: hiểu ngày nói theo kiểu thường ngày")
    @CsvSource({"chiều mai còn giờ không,2026-12-26,2026-12-26", "thứ hai tuần sau,2026-12-28,2026-12-28", "thứ 4,2026-12-30,2026-12-30", "ngày 5/1 còn chỗ không,2027-01-05,2027-01-05",
        "cuối tuần này,2026-12-26,2026-12-27", "tuần sau,2026-12-28,2027-01-03", "tôi muốn khám,2026-12-25,2027-01-01", "ngày 45/13,2026-12-25,2027-01-01"})
    void dates(String message, LocalDate from, LocalDate to) {
        Question q = Question.of(message, TODAY);
        assertEquals(List.of(from, to), List.of(q.from(), q.to()));
    }

    @Test
    @DisplayName("TL-05: nhận ra bác sĩ được gọi tên")
    void doctorNames() {
        List<String> all = List.of("Trần Quốc Vinh", "Lê Thị Minh Châu", "Nguyễn Hoài An");
        assertEquals(Optional.of("Trần Quốc Vinh"), SpecialtyHint.doctor("bác Vinh hôm nào khám", all));
        assertEquals(Optional.of("Lê Thị Minh Châu"), SpecialtyHint.doctor("mai co bs minh chau khong", all));
        assertEquals(Optional.empty(), SpecialtyHint.doctor("Khám an toàn không bác sĩ", all));
    }

    @Test
    @DisplayName("TL-05: buổi trong ngày")
    void periods() {
        assertEquals(Period.AFTERNOON, Question.of("chiều mai", TODAY).period());
        assertTrue(Period.EVENING.contains(LocalTime.of(17, 30)));
        assertFalse(Period.MORNING.contains(LocalTime.NOON));
    }

    @ParameterizedTest
    @DisplayName("TL-01: gợi ý đúng chuyên khoa từ lời kể, trẻ em vào khoa Nhi")
    @CsvSource({"Bé nhà mình ho và sốt,nhi", "Tôi bị ù tai mấy hôm nay,tmh", "mặt nổi nhiều mụn,da", "hay đau bụng sau khi ăn,noi", "dau hong,tmh", "Khám Nội tổng quát,noi"})
    void specialty(String message, String expected) {
        var known = List.of(new SpecialtyHint.Specialty("noi", "Nội tổng quát", "Sốt, ho, đau bụng"), new SpecialtyHint.Specialty("nhi", "Nhi", "Trẻ từ sơ sinh đến 15 tuổi"),
            new SpecialtyHint.Specialty("tmh", "Tai Mũi Họng", null), new SpecialtyHint.Specialty("da", "Da liễu", null));
        assertEquals(expected, SpecialtyHint.of(message, known).orElseThrow().id());
        assertTrue(SpecialtyHint.of("cho tôi hỏi chút", known).isEmpty());
    }
}
