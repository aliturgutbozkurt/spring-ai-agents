# Bölüm 4: Ajan İş Akışı Desenleri, Çoklu Ajanlar ve MCP

Tek bir dev prompta her şeyi yüklemek yerine görevleri **uzmanlaşmış ajanlara ve deterministik iş akışlarına** bölmek hem doğruluğu artırır hem maliyeti düşürür. Bu bölümde Spring AI'ın önerdiği 5 temel ajan desenini (Chain, Routing, Parallelization, Orchestrator-Workers, Evaluator-Optimizer) ve **MCP (Model Context Protocol)** entegrasyonunu kodlayacağız.

---

## Ders 4.1: Zincirleme (Prompt Chaining) ve Yönlendirme (Routing) Desenleri

### Dersin Hedefi
Karmaşık bir görevi ardışık adımlara bölen **Chain** desenini ve gelen isteği doğru uzman ajana yönlendiren **Routing** desenini uygulamak.

### 💊 Hap Bilgiler
- **Prompt Chaining:** Adım 1'in çıktısı Adım 2'nin girdisidir. Arada Java ile doğrulama (gate) koyarak hatalı çıktıyı erken yakalayabilirsiniz.
- **Routing (Maliyet + Kalite Hilesi):** Ucuz ve hızlı bir modelle (örn. `gpt-4o-mini`) niyeti sınıflandırın; basit SSS sorularını küçük modele, karmaşık hukuk/kod sorularını güçlü modele (`claude-sonnet` / `gpt-4o`) yönlendirin.

### 🛠️ Hands-On: Yönlendirmeli Çoklu Uzman Destek Sistemi

```java
@Service
public class RoutingAgentWorkflow {

    public record RouteDecision(String route, String reason) {}

    private final ChatClient routerClient;
    private final Map<String, String> specialistPrompts;
    private final ChatClient workerClient;

    public RoutingAgentWorkflow(ChatClient.Builder builder) {
        this.routerClient = builder.clone()
            .defaultSystem("""
                Kullanıcı mesajını şu rotalardan BİRİNE sınıflandır:
                - BILLING: fatura, ödeme, iade, abonelik
                - TECHNICAL: hata, API, kurulum, performans
                - GENERAL: diğer tüm sorular
                """)
            .build();

        this.workerClient = builder.clone().build();

        this.specialistPrompts = Map.of(
            "BILLING", "Sen finans ve faturalandırma uzmanısın. Kibar ve mevzuata uygun yanıt ver.",
            "TECHNICAL", "Sen kıdemli bir Spring Boot teknik destek mühendisisin. Somut çözüm adımları ver.",
            "GENERAL", "Sen genel müşteri temsilcisisin. Kısa ve net bilgi ver."
        );
    }

    public String handle(String userMessage) {
        RouteDecision decision = routerClient.prompt()
            .user(userMessage)
            .call()
            .entity(RouteDecision.class);

        String systemPrompt = specialistPrompts.getOrDefault(
            decision.route().toUpperCase(),
            specialistPrompts.get("GENERAL")
        );

        return workerClient.prompt()
            .system(systemPrompt)
            .user(userMessage)
            .call()
            .content();
    }
}
```

### 🧪 Mini Alıştırma
3 adımlı bir **Chain** servisi yazın: (1) Ham müşteri şikayetinden ana noktaları çıkar → (2) Öfkeli dili nötrleştir → (3) Kurumsal özür ve çözüm e-postası oluştur.

---

## Ders 4.2: Paralelleştirme (Parallelization) ve Java 21 Virtual Threads

### Dersin Hedefi
Birbirinden bağımsız LLM çağrılarını (bölümleme / oylama) **Java 21 Virtual Threads** ile eşzamanlı çalıştırarak toplam yanıt süresini katbekat düşürmek.

### 💊 Hap Bilgiler
- **I/O Beklemesi = Virtual Threads Cenneti:** LLM API çağrıları %99 ağ I/O beklemesidir. 4 uzman ajanı sırayla çağırmak 12 saniye sürerken, `Executors.newVirtualThreadPerTaskExecutor()` ile paralel çağırmak sadece en yavaş ajan kadar (~3 saniye) sürer.
- **İki Kullanım Biçimi:**
  1. **Sectioning (Bölümleme):** Aynı metni aynı anda Güvenlik, Performans ve Okunabilirlik ajanlarına inceletmek.
  2. **Voting (Oylama):** Kritik bir kararı 3 farklı prompt/modelden alıp çoğunluk oyunu seçmek.

### 🛠️ Hands-On: 3 Uzmanlı Paralel PR (Kod) Denetçisi

```java
@Service
public class ParallelCodeAuditWorkflow {

    private final ChatClient chatClient;

    public ParallelCodeAuditWorkflow(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public record AuditReport(String security, String performance, String maintainability) {}

    public AuditReport auditCode(String javaCode) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<String> secFuture = CompletableFuture.supplyAsync(
                () -> runSpecialist("Güvenlik açıklarına (SQLi, XSS, gizli anahtar) odaklan.", javaCode),
                executor
            );
            CompletableFuture<String> perfFuture = CompletableFuture.supplyAsync(
                () -> runSpecialist("Performans, N+1 sorgu ve bellek sızıntılarına odaklan.", javaCode),
                executor
            );
            CompletableFuture<String> cleanFuture = CompletableFuture.supplyAsync(
                () -> runSpecialist("SOLID ilkeleri ve okunabilirliğe odaklan.", javaCode),
                executor
            );

            CompletableFuture.allOf(secFuture, perfFuture, cleanFuture).join();
            return new AuditReport(secFuture.join(), perfFuture.join(), cleanFuture.join());
        }
    }

    private String runSpecialist(String role, String code) {
        return chatClient.prompt()
            .system(role + " En fazla 3 madde yaz.")
            .user(code)
            .call()
            .content();
    }
}
```

### 🧪 Mini Alıştırma
3 paralel raporun çıktısını dördüncü bir "Baş Mimar" çağrısıyla tek bir yönetici özetinde birleştirin.

---

## Ders 4.3: Orkestratör-İşçi (Orchestrator-Workers) Çoklu Ajan Mimarisi

### Dersin Hedefi
Alt görevlerin sayısının önceden bilinmediği karmaşık taleplerde, bir **Orkestratör** ajanın dinamik plan çıkarmasını ve **İşçi (Worker)** ajanların bu alt görevleri yürütmesini sağlamak.

### 💊 Hap Bilgiler
- **Parallelization'dan Farkı:** Parallelization'da alt görevler sabit (kodda tanımlı) iken, Orchestrator-Workers'da hangi alt görevlerin açılacağına **çalışma anında Orkestratör LLM** karar verir.
- **Sınır Koyun:** Orkestratörün en fazla `5` alt görev üretmesini prompt ve Java koduyla sınırlayın (`tasks.stream().limit(5)`), yoksa token maliyeti kontrolsüz büyür.

### 🛠️ Hands-On: Dinamik Pazar Araştırma ve Raporlama Orkestratörü

```java
@Service
public class OrchestratorWorkersWorkflow {

    public record SubTask(String title, String instruction) {}
    public record Plan(String analysis, List<SubTask> tasks) {}
    public record FinalReport(String analysis, List<String> workerOutputs) {}

    private final ChatClient chatClient;

    public OrchestratorWorkersWorkflow(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public FinalReport execute(String goal) {
        // 1. Orkestratör dinamik plan üretir
        Plan plan = chatClient.prompt()
            .system("""
                Verilen hedefi en fazla 4 bağımsız, net alt göreve böl.
                Her alt görev tek bir uzman tarafından tamamlanabilir olmalı.
                """)
            .user(goal)
            .call()
            .entity(Plan.class);

        // 2. İşçi ajanlar alt görevleri Virtual Threads ile paralel yürütür
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<String>> futures = plan.tasks().stream()
                .limit(4)
                .map(task -> CompletableFuture.supplyAsync(() ->
                    chatClient.prompt()
                        .system("Sadece verilen alt göreve odaklan ve uygulanabilir, kısa bir çıktı üret.")
                        .user("Görev: " + task.title() + "\nTalimat: " + task.instruction())
                        .call()
                        .content(), executor))
                .toList();

            List<String> results = futures.stream().map(CompletableFuture::join).toList();
            return new FinalReport(plan.analysis(), results);
        }
    }
}
```

### 🧪 Mini Alıştırma
`FinalReport` içine tüm işçi çıktılarını tutarlı bir dil ve başlık hiyerarşisiyle birleştiren `synthesizedSummary` alanı ekleyin.

---

## Ders 4.4: Değerlendirici-İyileştirici (Evaluator-Optimizer) Döngüsü

### Dersin Hedefi
Bir ajanın ürettiği çıktıyı ikinci bir **Eleştirmen (Evaluator)** ajana denetletip kriterler sağlanana kadar yinelemeli olarak iyileştiren öz-düzeltme (self-correction) döngüsü kurmak.

### 💊 Hap Bilgiler
- **Ne Zaman Kullanılır?** Net kalite kriterleri varsa (SQL doğrulama, teknik doküman yazımı, KVKK uyumlu metin üretimi) ve ilk deneme her zaman mükemmel olmuyorsa.
- **Sonsuz Döngü Koruması:** Her zaman `MAX_ITERATIONS = 3` gibi kesin bir üst sınır koyun!

### 🛠️ Hands-On: Kendi Kendini İyileştiren Teknik Yazar Ajanı

```java
@Service
public class EvaluatorOptimizerWorkflow {

    public record Evaluation(boolean approved, String feedback) {}
    public record RefinedResult(String content, int iterations, boolean approved) {}

    private final ChatClient chatClient;
    private static final int MAX_ITERATIONS = 3;

    public EvaluatorOptimizerWorkflow(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public RefinedResult generateWithQualityGate(String topic, String criteria) {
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

            if (eval.approved()) {
                return new RefinedResult(draft, i, true);
            }
            feedback = eval.feedback();
        }
        return new RefinedResult(draft, MAX_ITERATIONS, false);
    }
}
```

### 🧪 Mini Alıştırma
Evaluator ajanına ek olarak Java tarafında deterministik bir kural (örn. metin uzunluğu 500 karakteri geçmemeli ve yasaklı kelime içermemeli) ekleyin.

---

## Ders 4.5: MCP (Model Context Protocol): Spring AI ile MCP Server ve MCP Client

### Dersin Hedefi
Anthropic tarafından geliştirilen açık standart **MCP** ile Spring Boot servislerinizi tüm AI ajanlarına (Claude Desktop, IDE'ler, başka Spring AI ajanları) tek bir standartla açmak ve dış MCP sunucularını tüketmek.

### 💊 Hap Bilgiler
- **MCP = Yapay Zekânın USB-C'si:** Her ajan için ayrı REST adaptörü yazmak yerine bir kez **MCP Server** yazarsınız; tüm MCP uyumlu istemciler araçlarınızı otomatik keşfeder.
- **Spring AI Gücü:** Var olan `@Tool` sınıflarınızı tek bir `MethodToolCallbackProvider` bean'i ile anında MCP Server'a dönüştürebilirsiniz!

### 🛠️ Hands-On: 20 Satırda Spring AI MCP Server ve Client

**A) MCP Server (`pom.xml` + `McpServerConfig.java`):**

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-mcp-server-webmvc</artifactId>
</dependency>
```

```yaml
spring:
  ai:
    mcp:
      server:
        name: order-mcp-server
        version: 1.0.0
        type: SYNC
```

```java
@Configuration
public class McpServerConfig {

    @Bean
    ToolCallbackProvider orderToolCallbacks(OrderTools orderTools) {
        // Bölüm 2'de yazdığımız @Tool sınıfını MCP üzerinden dünyaya açıyoruz!
        return MethodToolCallbackProvider.builder()
            .toolObjects(orderTools)
            .build();
    }
}
```

**B) MCP Client (Başka bir Spring AI ajanından bu sunucuyu kullanma):**

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-mcp-client</artifactId>
</dependency>
```

```yaml
spring:
  ai:
    mcp:
      client:
        sse:
          connections:
            orders:
              url: http://localhost:8081
```

```java
@Service
public class McpPoweredAgent {

    private final ChatClient chatClient;

    public McpPoweredAgent(ChatClient.Builder builder, ToolCallbackProvider mcpTools) {
        this.chatClient = builder
            .defaultSystem("Dış MCP sunucularından gelen araçları kullanarak soruları yanıtla.")
            .defaultToolCallbacks(mcpTools)
            .build();
    }

    public String ask(String question) {
        return chatClient.prompt().user(question).call().content();
    }
}
```

### 🧪 Mini Alıştırma
MCP Server projenizi `8081` portunda, MCP Client projenizi `8080` portunda çalıştırın. `8080` üzerinden `"ORD-1042 siparişim nerede?"` diye sorduğunuzda isteğin MCP üzerinden `8081` portundaki `OrderTools`'a gittiğini doğrulayın.
