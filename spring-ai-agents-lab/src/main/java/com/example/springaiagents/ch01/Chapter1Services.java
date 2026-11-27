package com.example.springaiagents.ch01;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class Chapter1Services {

    public record TicketAnalysis(
        @JsonPropertyDescription("Talep kategorisi: FATURA, TEKNIK, IADE, DIGER")
        String category,
        @JsonPropertyDescription("Aciliyet seviyesi: 1 (düşük) ile 5 (kritik) arası")
        int urgency,
        @JsonPropertyDescription("Müşterinin duygu durumu: POZITIF, NOTR, OFKELI")
        String sentiment,
        @JsonPropertyDescription("Önerilen sonraki aksiyonlar listesi")
        List<String> recommendedActions
    ) {}

    public record ReceiptData(String merchant, String date, double totalAmount, String currency) {}

    private final ChatClient reviewClient;
    private final ChatClient triageClient;
    private final Resource reviewPromptTemplate;

    public Chapter1Services(
        ChatClient.Builder builder,
        @Value("classpath:/prompts/code-review.st") Resource reviewPromptTemplate
    ) {
        this.reviewClient = builder.clone()
            .defaultSystem("Sen kıdemli bir güvenlik ve performans odaklı kod denetçisisin.")
            .build();
        this.triageClient = builder.clone()
            .defaultSystem("Gelen müşteri mesajlarını analiz et ve yalnızca istenen şemada döndür.")
            .build();
        this.reviewPromptTemplate = reviewPromptTemplate;
    }

    public String reviewCode(String language, String focusArea, String code) {
        return reviewClient.prompt()
            .user(u -> u.text(reviewPromptTemplate)
                .param("language", language)
                .param("focusArea", focusArea)
                .param("code", code))
            .call()
            .content();
    }

    public TicketAnalysis triageTicket(String customerMessage) {
        return triageClient.prompt()
            .user(customerMessage)
            .call()
            .entity(TicketAnalysis.class);
    }
}
