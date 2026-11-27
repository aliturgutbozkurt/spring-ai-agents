package com.example.springaiagents.ch05;

import com.example.springaiagents.ch02.OrderTools;
import com.example.springaiagents.ch02.TokenAuditAdvisor;
import com.example.springaiagents.ch03.AgenticRetrievalTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.Map;

@Service
public class EnterpriseSupportAgent {

    private final ChatClient agentClient;

    public EnterpriseSupportAgent(
        ChatClient.Builder builder,
        ChatMemory chatMemory,
        AgenticRetrievalTools retrievalTools,
        OrderTools orderTools,
        RefundApprovalTools refundTools
    ) {
        this.agentClient = builder.clone()
            .defaultSystem("""
                Sen kurumsal müşteri operasyon ajanısın. Kuralların:
                1. Şirket politikaları için `searchPolicyDocs` aracını kullan, asla uydurma.
                2. Sipariş ve bakiye durumları için `getOrderStatus` ve `getMyBalance` araçlarını kullan.
                3. İade taleplerinde `requestRefundApproval` aracını kullan ve müşteriye onay numarasını (APR-...) bildir.
                4. Kısa, nazik ve profesyonel Türkçe kullan.
                """)
            .defaultAdvisors(
                new PiiAndGuardrailAdvisor(),
                new TokenAuditAdvisor(),
                MessageChatMemoryAdvisor.builder(chatMemory).build()
            )
            .defaultTools(retrievalTools, orderTools, refundTools)
            .build();
    }

    public String chat(String tenantId, String userId, String sessionId, String message) {
        String isolatedConversationId = tenantId + ":" + userId + ":" + sessionId;
        return agentClient.prompt()
            .user(message)
            .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, isolatedConversationId))
            .toolContext(Map.of("tenantId", tenantId, "userId", userId))
            .call()
            .content();
    }
}

@RestController
@RequestMapping("/api/v1/agent")
class EnterpriseAgentController {

    private final EnterpriseSupportAgent agent;
    private final RefundApprovalTools refundTools;

    EnterpriseAgentController(EnterpriseSupportAgent agent, RefundApprovalTools refundTools) {
        this.agent = agent;
        this.refundTools = refundTools;
    }

    public record ChatRequest(String sessionId, String message) {}
    public record ChatResponse(String reply) {}

    @PostMapping("/chat")
    public ChatResponse chat(
        @RequestHeader(value = "X-Tenant-Id", defaultValue = "acme-corp") String tenantId,
        @RequestHeader(value = "X-User-Id", defaultValue = "user-42") String userId,
        @RequestBody ChatRequest req
    ) {
        return new ChatResponse(agent.chat(tenantId, userId, req.sessionId(), req.message()));
    }

    @GetMapping("/approvals")
    public Collection<RefundApprovalTools.ApprovalTicket> listApprovals() {
        return refundTools.listAll();
    }

    @PostMapping("/approvals/{ticketId}/approve")
    public RefundApprovalTools.ApprovalTicket approve(@PathVariable String ticketId) {
        return refundTools.approveAndExecute(ticketId);
    }
}
