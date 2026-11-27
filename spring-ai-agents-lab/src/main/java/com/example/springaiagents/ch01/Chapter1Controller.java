package com.example.springaiagents.ch01;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.MediaType;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/ch01")
public class Chapter1Controller {

    private final ChatClient assistantChatClient;
    private final Chapter1Services services;

    public Chapter1Controller(ChatClient assistantChatClient, Chapter1Services services) {
        this.assistantChatClient = assistantChatClient;
        this.services = services;
    }

    @GetMapping("/chat")
    public String ask(@RequestParam String q) {
        return assistantChatClient.prompt().user(q).call().content();
    }

    public record ReviewRequest(String language, String focusArea, String code) {}

    @PostMapping("/code-review")
    public String review(@RequestBody ReviewRequest req) {
        return services.reviewCode(req.language(), req.focusArea(), req.code());
    }

    @PostMapping("/triage")
    public Chapter1Services.TicketAnalysis triage(@RequestBody String message) {
        return services.triageTicket(message);
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> stream(@RequestParam String q) {
        return assistantChatClient.prompt().user(q).stream().content();
    }

    @PostMapping(value = "/analyze-receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Chapter1Services.ReceiptData analyzeReceipt(@RequestParam("file") MultipartFile file) {
        String contentType = file.getContentType() != null ? file.getContentType() : "image/png";
        return assistantChatClient.prompt()
            .user(u -> u
                .text("Bu fiş görselinden mağaza adı, tarih, toplam tutar ve para birimini çıkar.")
                .media(MimeTypeUtils.parseMimeType(contentType), file.getResource()))
            .call()
            .entity(Chapter1Services.ReceiptData.class);
    }
}
