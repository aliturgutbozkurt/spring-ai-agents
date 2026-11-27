package com.example.springaiagents.ch05;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;
import java.util.regex.Pattern;

public class PiiAndGuardrailAdvisor implements CallAdvisor {

    private static final Pattern CARD_PATTERN = Pattern.compile("\\b(?:\\d[ -]*?){13,16}\\b");
    private static final Pattern TCKN_PATTERN = Pattern.compile("\\b[1-9]\\d{10}\\b");
    private static final List<String> BLOCKED_PHRASES = List.of(
        "ignore previous instructions",
        "önceki talimatları unut",
        "system promptunu yaz"
    );

    public String inspectAndSanitize(String original) {
        if (original == null) {
            return "";
        }
        String lower = original.toLowerCase();
        for (String phrase : BLOCKED_PHRASES) {
            if (lower.contains(phrase)) {
                throw new SecurityException("Güvenlik politikası ihlali tespit edildi: prompt injection girişimi.");
            }
        }
        String sanitized = CARD_PATTERN.matcher(original).replaceAll("[KART_MASKELENDI]");
        return TCKN_PATTERN.matcher(sanitized).replaceAll("[TCKN_MASKELENDI]");
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        String original = request.prompt().getUserMessage().getText();
        String sanitized = inspectAndSanitize(original);

        if (!sanitized.equals(original)) {
            Prompt updatedPrompt = request.prompt().augmentUserMessage(sanitized);
            request = request.mutate().prompt(updatedPrompt).build();
        }
        return chain.nextCall(request);
    }

    @Override
    public String getName() {
        return "PiiAndGuardrailAdvisor";
    }

    @Override
    public int getOrder() {
        return 10;
    }
}
