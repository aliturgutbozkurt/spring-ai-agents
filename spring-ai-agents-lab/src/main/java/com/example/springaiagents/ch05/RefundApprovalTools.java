package com.example.springaiagents.ch05;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RefundApprovalTools {

    public record ApprovalTicket(
        String ticketId,
        String orderId,
        double amount,
        String reason,
        String status
    ) {}

    private static final double AUTO_APPROVE_LIMIT = 1000.0;
    private final Map<String, ApprovalTicket> tickets = new ConcurrentHashMap<>();

    @Tool(description = "İade talebi oluşturur. 1000 TL altını otomatik onaylar; 1000 TL ve üzerini insan onayı (Human-in-the-Loop) kuyruğuna alır.")
    public ApprovalTicket requestRefundApproval(
        @ToolParam(description = "Sipariş numarası, örn: ORD-1043") String orderId,
        @ToolParam(description = "İade tutarı (TRY)") double amount,
        @ToolParam(description = "İade gerekçesi") String reason
    ) {
        String ticketId = "APR-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String status = amount < AUTO_APPROVE_LIMIT ? "AUTO_APPROVED" : "PENDING_HUMAN_APPROVAL";
        ApprovalTicket ticket = new ApprovalTicket(ticketId, orderId, amount, reason, status);
        tickets.put(ticketId, ticket);
        return ticket;
    }

    public ApprovalTicket approveAndExecute(String ticketId) {
        ApprovalTicket existing = tickets.get(ticketId);
        if (existing == null) {
            throw new IllegalArgumentException("Onay talebi bulunamadı: " + ticketId);
        }
        ApprovalTicket executed = new ApprovalTicket(
            existing.ticketId(),
            existing.orderId(),
            existing.amount(),
            existing.reason(),
            "EXECUTED"
        );
        tickets.put(ticketId, executed);
        return executed;
    }

    public Collection<ApprovalTicket> listAll() {
        return tickets.values();
    }
}
