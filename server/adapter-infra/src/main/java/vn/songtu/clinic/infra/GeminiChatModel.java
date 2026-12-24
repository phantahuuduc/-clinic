package vn.songtu.clinic.infra;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.songtu.clinic.application.assistant.out.ChatModel;

/**
 * Gemini qua API generateContent. Khóa chỉ đi trong header, không nằm trong địa chỉ hay nhật ký.
 * Nội dung mô hình trả về được gửi lại nguyên vẹn ở vòng sau, vì Gemini 3 trở lên từ chối lời gọi công cụ thiếu {@code thoughtSignature}.
 */
public final class GeminiChatModel implements ChatModel {

    private static final Logger LOG = LoggerFactory.getLogger(GeminiChatModel.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(12);

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final URI endpoint;
    private final String key;
    private final String model;
    /** Vừa bị từ chối thì nghỉ một lúc, để người dùng không phải chờ một lần gọi chắc chắn hỏng. */
    private volatile long restUntil = System.nanoTime();
    private volatile String restReason;

    public GeminiChatModel(String baseUrl, String key, String model) {
        this.endpoint = URI.create(baseUrl + "/models/" + model + ":generateContent");
        this.key = key;
        this.model = model;
    }

    @Override
    public String name() { return model; }

    @Override
    public void retryNow() { restUntil = System.nanoTime(); }

    @Override
    public Conversation open(String instructions, List<Line> history, List<Tool> tools) {
        ObjectNode body = json.createObjectNode();
        body.putObject("systemInstruction").putArray("parts").addObject().put("text", instructions);
        ArrayNode contents = body.putArray("contents");
        history.stream().dropWhile(l -> !l.fromUser()).forEach(l -> contents.addObject().put("role", l.fromUser() ? "user" : "model").putArray("parts").addObject().put("text", l.text()));
        if (!tools.isEmpty()) {
            ArrayNode declarations = body.putArray("tools").addObject().putArray("functionDeclarations");
            tools.forEach(t -> declare(declarations.addObject(), t));
        }
        ObjectNode config = body.putObject("generationConfig").put("maxOutputTokens", 2048);
        config.putObject("thinkingConfig").put("thinkingLevel", "low");
        return results -> {
            if (!results.isEmpty()) {
                ArrayNode parts = contents.addObject().put("role", "user").putArray("parts");
                results.forEach(r -> respond(parts.addObject().putObject("functionResponse"), r));
            }
            JsonNode content = send(body);
            contents.add(content);
            return step(content);
        };
    }

    private static void declare(ObjectNode f, Tool t) {
        f.put("name", t.name()).put("description", t.description());
        if (t.params().isEmpty()) return;
        ObjectNode properties = f.putObject("parameters").put("type", "object").putObject("properties");
        for (Param p : t.params()) {
            ObjectNode one = properties.putObject(p.name()).put("type", "string").put("description", p.description());
            if (!p.allowed().isEmpty()) p.allowed().forEach(one.putArray("enum")::add);
        }
    }

    private void respond(ObjectNode out, Result r) {
        if (r.call().id() != null) out.put("id", r.call().id());
        out.put("name", r.call().name()).putObject("response").set("result", json.valueToTree(r.output()));
    }

    private static Step step(JsonNode content) {
        StringBuilder text = new StringBuilder();
        List<Call> calls = new ArrayList<>();
        for (JsonNode part : content.path("parts")) {
            JsonNode call = part.get("functionCall");
            if (call != null) {
                Map<String, String> args = new LinkedHashMap<>();
                call.path("args").fields().forEachRemaining(e -> args.put(e.getKey(), e.getValue().asText()));
                calls.add(new Call(call.path("id").asText(null), call.path("name").asText(), args));
            } else if (!part.path("thought").asBoolean()) {
                text.append(part.path("text").asText(""));
            }
        }
        return new Step(text.isEmpty() ? null : text.toString(), calls);
    }

    private JsonNode send(ObjectNode body) {
        if (System.nanoTime() - restUntil < 0) throw new Unavailable(restReason);
        HttpResponse<String> response;
        try {
            response = http.send(HttpRequest.newBuilder(endpoint).timeout(TIMEOUT).header("Content-Type", "application/json").header("x-goog-api-key", key)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw rest("Không kết nối được máy chủ Gemini hoặc chờ quá lâu", Duration.ofSeconds(15));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Unavailable("Bị ngắt giữa chừng");
        }
        if (response.statusCode() != 200) throw refused(response.statusCode(), response.body());
        try {
            JsonNode candidate = json.readTree(response.body()).path("candidates").path(0);
            JsonNode content = candidate.path("content");
            if (!content.path("parts").isArray() || content.path("parts").isEmpty()) throw new Unavailable("Câu trả lời trống hoặc bị chặn: " + candidate.path("finishReason").asText("không rõ"));
            return content;
        } catch (JsonProcessingException e) {
            throw new Unavailable("Gemini trả về dữ liệu không đọc được");
        }
    }

    private Unavailable refused(int status, String body) {
        String why = reason(body);
        return switch (status) {
            case 401, 403 -> rest("Khóa Gemini bị từ chối (" + why + "). Tạo khóa mới trong Google AI Studio rồi thay vào GEMINI_API_KEY", Duration.ofMinutes(10));
            case 404 -> rest("Không có mô hình “" + model + "” hoặc khóa này không được dùng nó", Duration.ofMinutes(10));
            case 429 -> rest("Hết hạn mức gọi Gemini lúc này", Duration.ofMinutes(1));
            case 400 -> rest("Gemini không nhận yêu cầu (" + why + ")", Duration.ofSeconds(15));
            default -> rest("Máy chủ Gemini lỗi " + status, Duration.ofSeconds(15));
        };
    }

    /** Lý do dạng mã, ví dụ ACCESS_TOKEN_TYPE_UNSUPPORTED. Không lấy câu mô tả vì câu đó có thể nhắc lại dữ liệu đã gửi. */
    private String reason(String body) {
        try {
            JsonNode error = json.readTree(body).path("error");
            for (JsonNode d : error.path("details")) if (d.hasNonNull("reason")) return d.get("reason").asText();
            return error.path("status").asText("không rõ lý do");
        } catch (JsonProcessingException e) {
            return "không rõ lý do";
        }
    }

    private Unavailable rest(String reason, Duration time) {
        restReason = reason;
        restUntil = System.nanoTime() + time.toNanos();
        LOG.warn("Trợ lý: {} tạm không dùng được. {}", model, reason);
        return new Unavailable(reason);
    }
}
