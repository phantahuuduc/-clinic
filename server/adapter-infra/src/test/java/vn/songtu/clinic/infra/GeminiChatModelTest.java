package vn.songtu.clinic.infra;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.songtu.clinic.application.assistant.out.ChatModel.Line;
import vn.songtu.clinic.application.assistant.out.ChatModel.Param;
import vn.songtu.clinic.application.assistant.out.ChatModel.Result;
import vn.songtu.clinic.application.assistant.out.ChatModel.Step;
import vn.songtu.clinic.application.assistant.out.ChatModel.Tool;
import vn.songtu.clinic.application.assistant.out.ChatModel.Unavailable;

/** Bộ nối Gemini nói đúng giao thức với một máy chủ giả. */
class GeminiChatModelTest {

    private static final String KEY = "khoa-chi-dung-trong-kiem-thu";
    private record Answer(int status, String body) { }

    private final ObjectMapper json = new ObjectMapper();
    private final List<JsonNode> received = new ArrayList<>();
    private final List<String> paths = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private final Deque<Answer> answers = new ArrayDeque<>();
    private HttpServer server;
    private GeminiChatModel model;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", x -> {
            received.add(json.readTree(x.getRequestBody().readAllBytes()));
            paths.add(x.getRequestURI().toString());
            keys.add(x.getRequestHeaders().getFirst("x-goog-api-key"));
            Answer a = answers.remove();
            byte[] b = a.body().getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(a.status(), b.length);
            x.getResponseBody().write(b);
            x.close();
        });
        server.start();
        model = new GeminiChatModel("http://127.0.0.1:" + server.getAddress().getPort() + "/v1beta", KEY, "gemini-thu");
    }

    @AfterEach
    void stop() { server.stop(0); }

    private void says(String parts) { answers.add(new Answer(200, "{\"candidates\":[{\"content\":{\"role\":\"model\",\"parts\":[" + parts + "]},\"finishReason\":\"STOP\"}]}")); }

    private Step ask() { return model.open("Lời dặn", List.of(new Line(true, "Chào")), List.of()).next(List.of()); }

    @Test
    @DisplayName("TL-01: gọi công cụ hai vòng, chữ ký suy luận và mã lời gọi được gửi trả nguyên vẹn")
    void toolRoundTrip() {
        says("{\"functionCall\":{\"id\":\"c7\",\"name\":\"find_openings\",\"args\":{\"specialty\":\"Nhi\",\"days\":3}},\"thoughtSignature\":\"CHU-KY\"}");
        says("{\"text\":\"nghĩ thầm\",\"thought\":true},{\"text\":\"Còn chỗ \"},{\"text\":\"sáng mai.\"}");
        var tool = new Tool("find_openings", "Tìm giờ", List.of(new Param("period", "Buổi", List.of("MORNING", "ANY"))));
        var talk = model.open("Lời dặn", List.of(new Line(false, "lời chào của trợ lý"), new Line(true, "Khám cho bé")), List.of(tool, new Tool("my_appointments", "Lịch", List.of())));
        Step first = talk.next(List.of());
        assertEquals(Map.of("specialty", "Nhi", "days", "3"), first.calls().getFirst().args());
        Step second = talk.next(List.of(new Result(first.calls().getFirst(), List.of(Map.of("doctor", "An")))));
        assertEquals("Còn chỗ sáng mai.", second.text());

        JsonNode one = received.get(0);
        assertEquals("Lời dặn", one.at("/systemInstruction/parts/0/text").asText());
        assertEquals("user", one.at("/contents/0/role").asText(), "hội thoại phải bắt đầu bằng câu của người dùng");
        assertEquals("ANY", one.at("/tools/0/functionDeclarations/0/parameters/properties/period/enum/1").asText());
        assertFalse(one.at("/tools/0/functionDeclarations/1").has("parameters"));
        JsonNode two = received.get(1);
        assertEquals("CHU-KY", two.at("/contents/1/parts/0/thoughtSignature").asText());
        assertEquals("c7", two.at("/contents/2/parts/0/functionResponse/id").asText());
        assertEquals("An", two.at("/contents/2/parts/0/functionResponse/response/result/0/doctor").asText());
    }

    @Test
    @DisplayName("TL-02: khóa chỉ nằm trong header, không có trong địa chỉ hay thông báo lỗi")
    void keyStaysInHeader() {
        answers.add(new Answer(401, "{\"error\":{\"status\":\"UNAUTHENTICATED\",\"message\":\"" + KEY + "\",\"details\":[{\"reason\":\"ACCESS_TOKEN_TYPE_UNSUPPORTED\"}]}}"));
        Unavailable x = assertThrows(Unavailable.class, this::ask);
        assertEquals("/v1beta/models/gemini-thu:generateContent", paths.getFirst());
        assertEquals(KEY, keys.getFirst());
        assertTrue(x.getMessage().contains("ACCESS_TOKEN_TYPE_UNSUPPORTED"));
        assertFalse(x.getMessage().contains(KEY));
    }

    @Test
    @DisplayName("TL-05: bị từ chối thì nghỉ một lúc, không bắt người dùng chờ lại; bấm thử lại thì gọi ngay")
    void restsAfterRefusal() {
        answers.add(new Answer(429, "{}"));
        assertThrows(Unavailable.class, this::ask);
        assertThrows(Unavailable.class, this::ask);
        assertEquals(1, received.size());
        model.retryNow();
        says("{\"text\":\"OK\"}");
        assertEquals("OK", ask().text());
    }

    @Test
    @DisplayName("TL-05: câu trả lời bị chặn, trống hoặc hỏng định dạng đều báo không dùng được")
    void badAnswers() {
        for (Answer a : List.of(new Answer(200, "{\"candidates\":[{\"finishReason\":\"SAFETY\"}]}"), new Answer(200, "không phải json"), new Answer(500, "<html>"), new Answer(200, "{}"))) {
            answers.add(a);
            model.retryNow();
            assertThrows(Unavailable.class, this::ask, a.body());
        }
    }
}
