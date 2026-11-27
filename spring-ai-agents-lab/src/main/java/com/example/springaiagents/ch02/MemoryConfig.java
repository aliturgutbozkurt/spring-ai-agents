package com.example.springaiagents.ch02;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Configuration
public class MemoryConfig {

    @Bean
    ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
            .maxMessages(20)
            .build();
    }

    @Bean
    ChatClient statefulToolChatClient(
        ChatClient.Builder builder,
        ChatMemory chatMemory,
        OrderTools orderTools
    ) {
        return builder.clone()
            .defaultSystem("""
                Sen yardımcı bir e-ticaret destek ajanısın.
                Sipariş veya bakiye bilgilerini asla uydurma; her zaman araçları kullan.
                """)
            .defaultAdvisors(
                new TokenAuditAdvisor(),
                MessageChatMemoryAdvisor.builder(chatMemory).build()
            )
            .defaultTools(orderTools)
            .build();
    }
}

@RestController
@RequestMapping("/api/ch02")
class Chapter2Controller {

    private final ChatClient statefulToolChatClient;
    private final ChatMemory chatMemory;

    Chapter2Controller(ChatClient statefulToolChatClient, ChatMemory chatMemory) {
        this.statefulToolChatClient = statefulToolChatClient;
        this.chatMemory = chatMemory;
    }

    @PostMapping("/chat/{conversationId}")
    public String chat(
        @PathVariable String conversationId,
        @RequestHeader(value = "X-User-Id", defaultValue = "user-42") String userId,
        @RequestBody String message
    ) {
        return statefulToolChatClient.prompt()
            .user(message)
            .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
            .toolContext(Map.of("userId", userId))
            .call()
            .content();
    }

    @DeleteMapping("/chat/{conversationId}")
    public void clearMemory(@PathVariable String conversationId) {
        chatMemory.clear(conversationId);
    }
}
