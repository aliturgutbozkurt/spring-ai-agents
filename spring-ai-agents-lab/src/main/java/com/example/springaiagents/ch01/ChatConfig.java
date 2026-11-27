package com.example.springaiagents.ch01;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatConfig {

    @Bean
    ChatClient assistantChatClient(ChatClient.Builder builder) {
        return builder
            .defaultSystem("""
                Sen deneyimli bir Java ve Spring Boot mimarısın.
                Yanıtlarını kısa, net ve Türkçe ver.
                """)
            .build();
    }
}
