package vn.songtu.clinic.web;

import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Message;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.ModelStatus;
import vn.songtu.clinic.application.assistant.in.AssistantUseCases.Reply;
import vn.songtu.clinic.application.shared.Actor;

@RestController
@RequestMapping("/api/v1")
public class AssistantController {

    record ChatBody(List<Message> messages) { }

    private final AssistantUseCases assistant;

    public AssistantController(AssistantUseCases assistant) { this.assistant = assistant; }

    /** Khách chưa đăng nhập cũng hỏi được; {@code actor} khi đó là null. */
    @PostMapping("/assistant/chat")
    public Reply chat(Actor actor, ClientIp ip, @RequestBody ChatBody body) { return assistant.chat(actor, ip.value(), body.messages()); }

    @PostMapping("/admin/assistant/check")
    public List<ModelStatus> check(Actor actor) { return assistant.check(actor); }
}
