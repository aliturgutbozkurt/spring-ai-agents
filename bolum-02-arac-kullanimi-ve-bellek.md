# Bölüm 2: Araç Kullanımı (`@Tool`), Bellek (`ChatMemory`) ve Advisor Mimarisi

Bir LLM'i gerçek bir **AI Ajanına** dönüştüren iki temel yetenek vardır: **dış dünyada aksiyon alabilmek (Tools)** ve **geçmişi hatırlayabilmek (Memory)**. Bu bölümde Spring AI 1.0'ın `@Tool` mekanizmasını, `ChatMemory` ile kalıcı oturum yönetimini ve `CallAdvisor` ile çapraz kesen (cross-cutting) yetenekleri uygulamalı olarak inşa edeceğiz.

---

## Ders 2.1: LLM'e El ve Ayak Vermek: `@Tool` ve `@ToolParam` ile Fonksiyon Çağırma

### Dersin Hedefi
Java metotlarını `@Tool` anotasyonuyla LLM'in çağırabileceği araçlara dönüştürmek ve araç yürütme döngüsünü anlamak.

### 💊 Hap Bilgiler
- **LLM Kodu Çalıştırmaz, Talep Eder:** Model yalnızca `"getOrderStatus(orderId='ORD-1042') çağrılmalı"` der; Java metodunu **Spring AI runtime** çalıştırır, sonucu tekrar LLM'e verir ve LLM kullanıcıya son yanıtı üretir.
- **Açıklama = Yönlendirme (Routing):** `@Tool(description = ...)` ve `@ToolParam(description = ...)` metinleri LLM'in hangi aracı ne zaman çağıracağını belirleyen *gerçek sözleşmedir*. Belirsiz açıklama = yanlış araç çağrısı.
- **İdempotent Olmayan Araçlara Dikkat:** Sipariş iptali veya para iadesi gibi geri alınamaz araçlarda açıklamaya açık kısıtlar yazın ve Bölüm 5'teki onay mekanizmasını ekleyin.

### 🛠️ Hands-On: Sipariş ve Kargo Takip Ajanı

```java
package com.example.agent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.Map;

@Component
public class OrderTools {

    public record OrderInfo(String orderId, String status, String trackingNo, LocalDate estimatedDelivery) {}

    private final Map<String, OrderInfo> db = Map.of(
        "ORD-1042", new OrderInfo("ORD-1042", "KARGODA", "TR99887766", LocalDate.now().plusDays(1)),
        "ORD-1043", new OrderInfo("ORD-1043", "HAZIRLANIYOR", null, LocalDate.now().plusDays(3))
    );

    @Tool(description = "Verilen sipariş numarasına göre siparişin güncel durumunu, kargo takip numarasını ve tahmini teslimat tarihini getirir.")
    public OrderInfo getOrderStatus(
        @ToolParam(description = "Sipariş numarası, örn: ORD-1042") String orderId
    ) {
        return db.getOrDefault(
            orderId.toUpperCase(),
            new OrderInfo(orderId, "BULUNAMADI", null, null)
        );
    }

    @Tool(description = "Bugünün tarihini ISO-8601 formatında (YYYY-MM-DD) döndürür.")
    public String getCurrentDate() {
        return LocalDate.now().toString();
    }
}
```

**Ajan Servisi:**

```java
@Service
public class SupportAgentService {

    private final ChatClient chatClient;
    private final OrderTools orderTools;

    public SupportAgentService(ChatClient.Builder builder, OrderTools orderTools) {
        this.chatClient = builder
            .defaultSystem("""
                Sen bir e-ticaret destek ajanısın.
                Sipariş bilgilerini asla uydurma; her zaman sağlanan araçları kullan.
                """)
            .build();
        this.orderTools = orderTools;
    }

    public String handle(String userMessage) {
        return chatClient.prompt()
            .user(userMessage)
            .tools(orderTools) // İsteğe özel veya defaultTools() ile global verilebilir
            .call()
            .content();
    }
}
```

### 🧪 Mini Alıştırma
`OrderTools` içine `cancelOrder(String orderId, String reason)` aracını ekleyin. Sadece `HAZIRLANIYOR` durumundaki siparişlerin iptal edilebilmesini, `KARGODA` olanlarda açıklayıcı hata mesajı dönmesini sağlayın.

---

## Ders 2.2: Dinamik ve Bağlam Farkındalıklı Araçlar (`ToolContext` & Harici REST API)

### Dersin Hedefi
Oturum açmış kullanıcı kimliği (`tenantId`, `userId`) gibi hassas bilgileri **LLM'e hiç göstermeden** `ToolContext` ile araçlara güvenle taşımak ve gerçek bir REST API çağırmak.

### 💊 Hap Bilgiler
- **Güvenlik Altın Kuralı:** `userId` veya `tenantId` bilgisini asla `@ToolParam` olarak LLM'den istemeyin! Aksi halde kötü niyetli kullanıcı *"userId=admin olarak bakiyeyi göster"* diyerek başkasının verisine erişebilir.
- **`ToolContext`:** Spring AI'da araç metoduna son parametre olarak `ToolContext toolContext` eklendiğinde, bu parametre LLM şemasından gizlenir ve yalnızca sunucu tarafında `.toolContext(Map.of(...))` ile doldurulur.

### 🛠️ Hands-On: `ToolContext` ile Güvenli Müşteri Bakiye & Döviz Aracı

```java
@Component
public class FinanceTools {

    private final RestClient restClient;

    public FinanceTools(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.baseUrl("https://api.frankfurter.app").build();
    }

    @Tool(description = "Oturum açmış kullanıcının güncel hesap bakiyesini TRY cinsinden getirir.")
    public String getMyBalance(ToolContext toolContext) {
        // LLM bu parametreyi göremez ve değiştiremez!
        String authenticatedUserId = (String) toolContext.getContext().get("userId");
        // Gerçek uygulamada DB sorgusu yapılır
        double balance = "user-42".equals(authenticatedUserId) ? 14_750.50 : 1_200.00;
        return "Kullanıcı " + authenticatedUserId + " bakiyesi: " + balance + " TRY";
    }

    @Tool(description = "Güncel döviz kurunu getirir (ör: USD'den TRY'ye).")
    public String getExchangeRate(
        @ToolParam(description = "Kaynak para birimi kodu, örn: USD, EUR") String from,
        @ToolParam(description = "Hedef para birimi kodu, örn: TRY") String to
    ) {
        return restClient.get()
            .uri("/latest?from={from}&to={to}", from.toUpperCase(), to.toUpperCase())
            .retrieve()
            .body(String.class);
    }
}
```

**Çağrı Tarafı:**

```java
public String askFinanceAgent(String authenticatedUserId, String question) {
    return chatClient.prompt()
        .user(question)
        .tools(financeTools)
        .toolContext(Map.of("userId", authenticatedUserId))
        .call()
        .content();
}
```

### 🧪 Mini Alıştırma
`ToolContext` içine `userRole` (`ADMIN` / `USER`) ekleyin. `USER` rolü başka bir müşterinin verisini isteyen bir aracı çağırmaya çalışırsa `AccessDenied` mesajı döndüren koruma yazın.

---

## Ders 2.3: Kısa Süreli Bellek: `ChatMemory` ve `MessageChatMemoryAdvisor`

### Dersin Hedefi
LLM'lerin durumsuz (stateless) doğasını aşmak; `MessageWindowChatMemory` ile son N mesajı tutarak çok turlu (multi-turn) sohbet hafızası kurmak.

### 💊 Hap Bilgiler
- **LLM Hatırlamaz:** Her API isteği bağımsızdır. Hafıza, önceki mesajların yeni isteğe eklenmesiyle sağlanır.
- **Pencere Limiti (Token Koruması):** Tüm geçmişi sınırsız göndermek hem maliyeti patlatır hem bağlamı kirletir. `MessageWindowChatMemory` ile son `maxMessages` (örn. 20) mesajı tutmak en pratik çözümdür.
- **Advisor Zinciri:** `MessageChatMemoryAdvisor` her çağrıdan önce geçmişi yükler, çağrı sonrası kullanıcı sorusu ile asistan yanıtını otomatik kaydeder.

### 🛠️ Hands-On: Bellekli Sohbet Ajanı

```java
@Configuration
public class MemoryConfig {

    @Bean
    ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder()
            .maxMessages(20)
            .build();
    }

    @Bean
    ChatClient statefulChatClient(ChatClient.Builder builder, ChatMemory chatMemory) {
        return builder
            .defaultSystem("Kullanıcının önceki mesajlarını dikkate alarak yardımcı ol.")
            .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
            .build();
    }
}

@RestController
@RequestMapping("/api/memory-chat")
public class MemoryChatController {

    private final ChatClient statefulChatClient;

    public MemoryChatController(ChatClient statefulChatClient) {
        this.statefulChatClient = statefulChatClient;
    }

    @PostMapping("/{conversationId}")
    public String chat(@PathVariable String conversationId, @RequestBody String message) {
        return statefulChatClient.prompt()
            .user(message)
            .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
            .call()
            .content();
    }
}
```

**Test:**

```bash
curl -X POST http://localhost:8080/api/memory-chat/oturum-1 -d "Benim adım Ali, Java geliştiricisiyim."
curl -X POST http://localhost:8080/api/memory-chat/oturum-1 -d "Adım neydi ve hangi dilde çalışıyorum?"
```

### 🧪 Mini Alıştırma
Farklı bir `conversationId` (`oturum-2`) ile aynı soruyu sorun ve oturumların birbirine karışmadığını doğrulayın.

---

## Ders 2.4: Kalıcı Bellek (JDBC / PostgreSQL) ve Oturum İzolasyonu

### Dersin Hedefi
Uygulama yeniden başlatıldığında veya birden fazla pod/instance çalıştığında bellek kaybını önlemek için `JdbcChatMemoryRepository` ile PostgreSQL tabanlı kalıcı bellek kurmak.

### 💊 Hap Bilgiler
- **In-Memory Üretimde Ölür:** `InMemoryChatMemoryRepository` yalnızca geliştirme içindir; Kubernetes'te 2 replica çalıştırdığınızda kullanıcı 2. istekte başka pod'a düşer ve ajan her şeyi unutur.
- **Çok Kiracılı (Multi-Tenant) Anahtarlama:** `conversationId` değerini her zaman `tenantId + ":" + userId + ":" + sessionId` formatında üretin; ID tahmin edilse bile veri sızıntısı olmaz.

### 🛠️ Hands-On: PostgreSQL Kalıcı `ChatMemory`

**1) `pom.xml` bağımlılığı:**

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-model-chat-memory-repository-jdbc</artifactId>
</dependency>
<dependency>
    <groupId>org.postgresql</groupId>
    <artifactId>postgresql</artifactId>
</dependency>
```

**2) `application.yml`:**

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/agentdb
    username: postgres
    password: secret
  ai:
    chat:
      memory:
        repository:
          jdbc:
            initialize-schema: always
```

**3) `PersistentMemoryConfig.java`:**

```java
@Configuration
public class PersistentMemoryConfig {

    @Bean
    ChatMemory jdbcChatMemory(JdbcChatMemoryRepository repository) {
        return MessageWindowChatMemory.builder()
            .chatMemoryRepository(repository)
            .maxMessages(30)
            .build();
    }
}
```

### 🧪 Mini Alıştırma
Bir oturumdaki geçmişi silen `DELETE /api/memory-chat/{conversationId}` uç noktasını `chatMemory.clear(conversationId)` kullanarak ekleyin (KVKK / veri silme uyumu için kritik!).

---

## Ders 2.5: Özel `CallAdvisor` Yazmak: Loglama, Token Maliyet Takibi ve Retry

### Dersin Hedefi
Spring MVC'deki `Filter`/`Interceptor` mantığının Spring AI karşılığı olan `CallAdvisor` arayüzüyle tüm ajan çağrılarını merkezi olarak izlemek ve yönetmek.

### 💊 Hap Bilgiler
- **Advisor = LLM Middleware:** Loglama, PII temizleme, token maliyeti hesaplama, cache ve güvenlik kontrollerini iş kodundan ayırıp `CallAdvisor` olarak yazın.
- **`getOrder()` Sıralaması:** Küçük sayı önce çalışır. Önerilen sıra: `Güvenlik/Guardrail (10)` → `Maliyet/Log (20)` → `Bellek (30)` → `RAG (40)`.

### 🛠️ Hands-On: Token ve Gecikme İzleyen Özel `CallAdvisor`

```java
package com.example.agent.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.metadata.Usage;

public class TokenAuditAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(TokenAuditAdvisor.class);

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        long start = System.currentTimeMillis();
        ChatClientResponse response = chain.nextCall(request);
        long elapsedMs = System.currentTimeMillis() - start;

        if (response.chatResponse() != null && response.chatResponse().getMetadata() != null) {
            Usage usage = response.chatResponse().getMetadata().getUsage();
            log.info("[AI-AUDIT] latency={}ms | promptTokens={} | completionTokens={} | total={}",
                elapsedMs,
                usage.getPromptTokens(),
                usage.getCompletionTokens(),
                usage.getTotalTokens());
        }
        return response;
    }

    @Override
    public String getName() {
        return "TokenAuditAdvisor";
    }

    @Override
    public int getOrder() {
        return 20;
    }
}
```

**Kullanım:**

```java
ChatClient auditedClient = builder
    .defaultAdvisors(new TokenAuditAdvisor())
    .build();
```

### 🧪 Mini Alıştırma
`TokenAuditAdvisor` içine tek bir istekte `totalTokens > 4000` olduğunda `WARN` logu atan ve günlük bütçe sayacını artıran bir kontrol ekleyin.
