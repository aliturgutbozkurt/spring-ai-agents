package com.example.springaiagents.ch02;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;

@Component
public class OrderTools {

    public record OrderInfo(String orderId, String status, String trackingNo, LocalDate estimatedDelivery) {}

    private final Map<String, OrderInfo> orders = Map.of(
        "ORD-1042", new OrderInfo("ORD-1042", "KARGODA", "TR99887766", LocalDate.now().plusDays(1)),
        "ORD-1043", new OrderInfo("ORD-1043", "HAZIRLANIYOR", null, LocalDate.now().plusDays(3))
    );

    @Tool(description = "Verilen sipariş numarasına göre siparişin güncel durumunu, kargo takip numarasını ve tahmini teslimat tarihini getirir.")
    public OrderInfo getOrderStatus(
        @ToolParam(description = "Sipariş numarası, örn: ORD-1042") String orderId
    ) {
        if (orderId == null || orderId.isBlank()) {
            return new OrderInfo("", "GECERSIZ_ID", null, null);
        }
        return orders.getOrDefault(
            orderId.trim().toUpperCase(),
            new OrderInfo(orderId, "BULUNAMADI", null, null)
        );
    }

    @Tool(description = "Oturum açmış kullanıcının güncel hesap bakiyesini TRY cinsinden getirir.")
    public String getMyBalance(ToolContext toolContext) {
        String userId = toolContext != null && toolContext.getContext().get("userId") != null
            ? toolContext.getContext().get("userId").toString()
            : "anonymous";
        double balance = "user-42".equals(userId) ? 14_750.50 : 1_200.00;
        return "Kullanıcı " + userId + " güncel bakiyesi: " + balance + " TRY";
    }

    @Tool(description = "Bugünün tarihini ISO-8601 formatında (YYYY-MM-DD) döndürür.")
    public String getCurrentDate() {
        return LocalDate.now().toString();
    }
}
