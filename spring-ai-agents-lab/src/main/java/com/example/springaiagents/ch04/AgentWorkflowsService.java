package com.example.springaiagents.ch04;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

@Service
public class AgentWorkflowsService {

    public record RouteDecision(String route, String reason) {}
    public record AuditReport(String security, String performance, String maintainability) {}
    public record SubTask(String title, String instruction) {}
    public record Plan(String analysis, List<SubTask> tasks) {}
    public record FinalReport(String analysis, List<String> workerOutputs) {}
    public record Evaluation(boolean approved, String feedback) {}
    public record RefinedResult(String content, int iterations, boolean approved) {}

    private static final int MAX_ITERATIONS = 3;

    private final ChatClient chatClient;
    private final Map<String, String> specialistPrompts = Map.of(
        "BILLING", "Sen finans ve faturalandırma uzmanısın. Kibar ve mevzuata uygun yanıt ver.",
        "TECHNICAL", "Sen kıdemli bir Spring Boot teknik destek mühendisisin. Somut çözüm adımları ver.",
        "GENERAL", "Sen genel müşteri temsilcisisin. Kısa ve net bilgi ver."
    );

    public AgentWorkflowsService(ChatClient.Builder builder) {
        this.chatClient = builder.clone().build();
    }

    // Ders 4.1: Routing Deseni
    public String routeAndAnswer(String userMessage) {
        RouteDecision decision = chatClient.prompt()
            .system("""
                Kullanıcı mesajını şu rotalardan BİRİNE sınıflandır:
                - BILLING: fatura, ödeme, iade, abonelik
                - TECHNICAL: hata, API, kurulum, performans
                - GENERAL: diğer tüm sorular
                """)
            .user(userMessage)
            .call()
            .entity(RouteDecision.class);

        String prompt = specialistPrompts.getOrDefault(
            decision != null && decision.route() != null ? decision.route().toUpperCase() : "GENERAL",
            specialistPrompts.get("GENERAL")
        );

        return chatClient.prompt()
            .system(prompt)
            .user(userMessage)
            .call()
            .content();
    }

    // Ders 4.2: Java 21 Virtual Threads ile Paralelleştirme
    public AuditReport parallelCodeAudit(String javaCode) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<String> sec = CompletableFuture.supplyAsync(
                () -> runSpecialist("Güvenlik açıklarına (SQLi, XSS, gizli anahtar) odaklan.", javaCode),
                executor
            );
            CompletableFuture<String> perf = CompletableFuture.supplyAsync(
                () -> runSpecialist("Performans, N+1 sorgu ve bellek sızıntılarına odaklan.", javaCode),
                executor
            );
            CompletableFuture<String> clean = CompletableFuture.supplyAsync(
                () -> runSpecialist("SOLID ilkeleri ve okunabilirliğe odaklan.", javaCode),
                executor
            );

            CompletableFuture.allOf(sec, perf, clean).join();
            return new AuditReport(sec.join(), perf.join(), clean.join());
        }
    }

    // Ders 4.3: Orkestratör-İşçi (Orchestrator-Workers)
    public FinalReport orchestrate(String goal) {
        Plan plan = chatClient.prompt()
            .system("Verilen hedefi en fazla 4 bağımsız, net alt göreve böl.")
            .user(goal)
            .call()
            .entity(Plan.class);

        List<SubTask> tasks = plan != null && plan.tasks() != null ? plan.tasks() : List.of();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<String>> futures = tasks.stream()
                .limit(4)
                .map(task -> CompletableFuture.supplyAsync(() ->
                    chatClient.prompt()
                        .system("Sadece verilen alt göreve odaklan ve kısa, uygulanabilir bir çıktı üret.")
                        .user("Görev: " + task.title() + "\nTalimat: " + task.instruction())
                        .call()
                        .content(), executor))
                .toList();

            List<String> outputs = futures.stream().map(CompletableFuture::join).toList();
            return new FinalReport(plan != null ? plan.analysis() : "", outputs);
        }
    }

    // Ders 4.4: Değerlendirici-İyileştirici (Evaluator-Optimizer)
    public RefinedResult evaluateAndOptimize(String topic, String criteria) {
        String draft = "";
        String feedback = "";

        for (int i = 1; i <= MAX_ITERATIONS; i++) {
            String userPrompt = feedback.isEmpty()
                ? "Konu: " + topic + "\nKriterler: " + criteria
                : "Önceki taslak:\n" + draft + "\n\nGeri bildirim:\n" + feedback + "\nTaslağı buna göre iyileştir.";

            draft = chatClient.prompt()
                .system("Sen teknik içerik yazarısın. Verilen kriterlere tam uy.")
                .user(userPrompt)
                .call()
                .content();

            Evaluation eval = chatClient.prompt()
                .system("Sen katı bir editörsün. Metni kriterlere göre değerlendir; eksik varsa somut geri bildirim ver.")
                .user("Kriterler: " + criteria + "\n\nMetin:\n" + draft)
                .call()
                .entity(Evaluation.class);

            if (eval != null && eval.approved()) {
                return new RefinedResult(draft, i, true);
            }
            feedback = eval != null ? eval.feedback() : "Kriterlere daha sıkı uy.";
        }
        return new RefinedResult(draft, MAX_ITERATIONS, false);
    }

    private String runSpecialist(String role, String code) {
        return chatClient.prompt()
            .system(role + " En fazla 3 madde yaz.")
            .user(code)
            .call()
            .content();
    }
}

@RestController
@RequestMapping("/api/ch04")
class Chapter4Controller {

    private final AgentWorkflowsService workflows;

    Chapter4Controller(AgentWorkflowsService workflows) {
        this.workflows = workflows;
    }

    @PostMapping("/route")
    public String route(@RequestBody String message) {
        return workflows.routeAndAnswer(message);
    }

    @PostMapping("/parallel-audit")
    public AgentWorkflowsService.AuditReport parallelAudit(@RequestBody String code) {
        return workflows.parallelCodeAudit(code);
    }

    @PostMapping("/orchestrate")
    public AgentWorkflowsService.FinalReport orchestrate(@RequestBody String goal) {
        return workflows.orchestrate(goal);
    }

    public record OptimizeRequest(String topic, String criteria) {}

    @PostMapping("/optimize")
    public AgentWorkflowsService.RefinedResult optimize(@RequestBody OptimizeRequest req) {
        return workflows.evaluateAndOptimize(req.topic(), req.criteria());
    }
}
