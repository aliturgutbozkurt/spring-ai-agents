# Bölüm 1: Spring AI Temelleri ve Akıllı İstemci Mimarisi

Bu bölümde geleneksel bir LLM çağrısı ile gerçek bir **AI Ajanı** arasındaki farkı netleştirecek, Spring AI'ın temel yapı taşı olan `ChatClient` API'sini kuracak ve yapısal çıktı, streaming ile görsel analiz yeteneklerini uygulamalı olarak geliştireceğiz.

---

## Ders 1.1: AI Ajanı Nedir? Spring AI Neden Kurumsal Java İçin Doğru Seçim?

### Dersin Hedefi
Basit chatbot, iş akışı (workflow) ve otonom ajan kavramlarını ayırt etmek; Spring AI'ın kurumsal Java mimarisindeki yerini kavramak.

### 💊 Hap Bilgiler
- **Chatbot ≠ Ajan:** Chatbot yalnızca metin üretir. **AI Ajanı** ise *algılar → akıl yürütür → araç (tool) kullanır → sonucu gözlemler → hedefe ulaşana kadar döngüyü sürdürür*.
- **Taşınabilirlik (Portability):** Spring AI, `JdbcTemplate` veritabanları için neyse LLM'ler için odur. Kodunuzu değiştirmeden yalnızca bağımlılık ve `application.yml` ayarıyla OpenAI'dan Claude, Gemini veya yerel Ollama'ya geçebilirsiniz.
- **Kurumsal Hazırlık:** Spring Security, Spring Data, Micrometer, Virtual Threads ve Dependency Injection ile doğal bütünleşme sağlar; "Python servisi ayrı, Java backend ayrı" karmaşasını ortadan kaldırır.
- **Altın Kural:** Deterministik bir `if/else` veya tek bir LLM çağrısı işinizi çözüyorsa ajan kurmayın. Ajanı yalnızca **adım sayısı ve kullanılacak araçlar çalışma anında belli olan** problemlerde kullanın.

### 🛠️ Hands-On: Ajanın 4 Temel Bileşenini Modelleme

Spring AI'da bir ajanın anatomisi dört Spring bileşenine karşılık gelir:

```text
+-------------------------------------------------------------------+
|                        SPRING AI AJANI                            |
|                                                                   |
|  1. Beyin (LLM)       -> ChatClient / ChatModel                   |
|  2. Bellek (Memory)   -> ChatMemory + VectorStore                 |
|  3. Eller (Tools)     -> @Tool metotları + MCP Client             |
|  4. Kurallar (Guard)  -> CallAdvisor / StreamAdvisor zinciri      |
+-------------------------------------------------------------------+
```

Aşağıdaki küçük mimari kontrol sınıfı, ajan projelerimizde kullanacağımız temel arayüz sözleşmesini gösterir:

```java
package com.example.agent.core;

public record AgentRequest(String conversationId, String userId, String message) {}

public record AgentResponse(
    String answer,
    int toolCallsCount,
    long latencyMs
) {}
```

### 🧪 Mini Alıştırma
Kendi çalıştığınız projede şu iki senaryoyu sınıflandırın: (a) Kullanıcının faturasını PDF'ten okuyup JSON'a çevirme, (b) Kullanıcının "geçen ayki en yüksek harcamamı iade et" talebini yetki kontrolü yapıp API üzerinden işleme. Hangisi tek çağrı, hangisi gerçek bir ajandır?

---

## Ders 1.2: İlk Spring AI Projesi: `ChatClient` Akıcı API ve Çoklu Model Geçişi

### Dersin Hedefi
Maven bağımlılıklarını yapılandırmak, `ChatClient` bean'ini oluşturmak ve ilk çalışan REST uç noktasını ayağa kaldırmak.

### 💊 Hap Bilgiler
- **`ChatClient` vs `ChatModel`:** `ChatModel` düşük seviyeli sağlayıcı arayüzüdür. Uygulama kodunda her zaman akıcı (fluent) API sunan **`ChatClient`** kullanın.
- **Builder Deseni:** Spring Boot otomatik olarak `ChatClient.Builder` bean'ini üretir. Birden fazla ajanınız varsa her biri için farklı varsayılan `systemPrompt` ve araçlarla ayrı `ChatClient` bean'i tanımlayabilirsiniz.
- **Sıfır Kod Değişikliği ile Model Değişimi:** OpenAI yerine yerel Ollama kullanmak için sadece starter bağımlılığını değiştirmeniz yeterlidir.

### 🛠️ Hands-On: İlk Spring AI Uygulaması

**1) `pom.xml` (Spring AI BOM + OpenAI Starter):**

```xml
<properties>
    <java.version>21</java.version>
    <spring-ai.version>1.0.0</spring-ai.version>
</properties>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.ai</groupId>
            <artifactId>spring-ai-bom</artifactId>
            <version>${spring-ai.version}</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.ai</groupId>
        <artifactId>spring-ai-starter-model-openai</artifactId>
    </dependency>
    <!-- Yerel ücretsiz çalışma için üstteki yerine şunu kullanabilirsiniz:
    <dependency>
        <groupId>org.springframework.ai</groupId>
        <artifactId>spring-ai-starter-model-ollama</artifactId>
    </dependency>
    -->
</dependencies>
```

**2) `src/main/resources/application.yml`:**

```yaml
spring:
  application:
    name: spring-ai-agents-lab
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      chat:
        options:
          model: gpt-4o-mini
          temperature: 0.2
```

**3) `ChatConfig.java` ve `AssistantController.java`:**

```java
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

@RestController
@RequestMapping("/api/chat")
public class AssistantController {

    private final ChatClient chatClient;

    public AssistantController(ChatClient assistantChatClient) {
        this.chatClient = assistantChatClient;
    }

    @GetMapping
    public String ask(@RequestParam String q) {
        return chatClient.prompt()
            .user(q)
            .call()
            .content();
    }
}
```

**4) Test Etme:**

```bash
export OPENAI_API_KEY="sk-..."
./mvnw spring-boot:run

curl -G "http://localhost:8080/api/chat" \
  --data-urlencode "q=Spring AI ChatClient neden kullanılır?"
```

### 🧪 Mini Alıştırma
`temperature` değerini `0.0` ve `0.9` yaparak aynı soruyu iki kez sorun. Ajanlarda karar verme ve araç çağırma için neden düşük `temperature` (`0.0 - 0.2`) tercih edildiğini gözlemleyin.

---

## Ders 1.3: Prompt Mühendisliği, `PromptTemplate` ve Rol Hiyerarşisi

### Dersin Hedefi
Promptları Java kodunun içine gömmek yerine `.st` (StringTemplate) dosyalarında yönetmek ve `system` / `user` rol ayrımını doğru kurmak.

### 💊 Hap Bilgiler
- **Promptlar Kod Değil, Varlıktır (Artifact):** Uzun promptları `src/main/resources/prompts/*.st` dosyalarında tutun; versiyon takibi ve ekip içi inceleme (code review) kolaylaşır.
- **Rol Hiyerarşisi:** Kurallar, sınırlar ve persona **her zaman `system`** mesajına; dinamik kullanıcı girdisi **her zaman `user`** mesajına konmalıdır. Asla kullanıcı girdisini `system` mesajına string birleştirme (`+`) ile eklemeyin!
- **Parametre Enjeksiyonu:** `param("key", value)` kullanarak güvenli şablon doldurma yapın.

### 🛠️ Hands-On: Harici Şablon Dosyası ile Kod İnceleme Ajanı

**1) `src/main/resources/prompts/code-review.st`:**

```text
Aşağıdaki {language} kodunu incele.
Odak alanın: {focusArea}.

Kurallar:
1. En kritik 3 sorunu maddeler halinde yaz.
2. Her sorun için düzeltilmiş kod parçası ver.
3. Gereksiz övgü veya uzun giriş cümlesi yazma.

İncelenecek kod:
```
{code}
```
```

**2) `CodeReviewService.java`:**

```java
@Service
public class CodeReviewService {

    private final ChatClient chatClient;
    private final Resource reviewPromptTemplate;

    public CodeReviewService(
        ChatClient.Builder builder,
        @Value("classpath:/prompts/code-review.st") Resource reviewPromptTemplate
    ) {
        this.chatClient = builder
            .defaultSystem("Sen kıdemli bir güvenlik ve performans odaklı kod denetçisisin.")
            .build();
        this.reviewPromptTemplate = reviewPromptTemplate;
    }

    public String review(String language, String focusArea, String code) {
        return chatClient.prompt()
            .user(u -> u.text(reviewPromptTemplate)
                .param("language", language)
                .param("focusArea", focusArea)
                .param("code", code))
            .call()
            .content();
    }
}
```

### 🧪 Mini Alıştırma
`prompts/bug-triage.st` şablonu oluşturun; gelen hata logunu alıp öncelik (`P0/P1/P2`), olası kök neden ve ilk aksiyon adımlarını üreten bir servis yazın.

---

## Ders 1.4: Yapısal Çıktılar (Structured Output): LLM Yanıtını Java `record` Nesnesine Dönüştürme

### Dersin Hedefi
Serbest metin yerine tip güvenli (type-safe) Java `record`, `List` veya `Map` nesneleri üreterek ajan çıktılarını downstream servislere güvenle aktarmak.

### 💊 Hap Bilgiler
- **`.entity(MyRecord.class)` Sihri:** Spring AI, Java sınıfından otomatik olarak JSON Schema üretir, prompta format talimatı ekler ve dönen JSON'ı Jackson ile Java nesnesine dönüştürür.
- **Ajanlar İçin Kritik:** Bir ajanın başka bir servise veya veritabanına veri yazabilmesi için serbest metin değil, **garantili şema** gerekir.
- **`@JsonPropertyDescription`:** Alanlara açıklama eklemek LLM'in doğru değeri üretme başarısını dramatik biçimde artırır.
- **Koleksiyon Dönüşü:** Liste almak için `new ParameterizedTypeReference<List<TaskItem>>() {}` kullanılır.

### 🛠️ Hands-On: Destek Talebi Sınıflandırıcı (Triage)

```java
package com.example.agent.triage;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import java.util.List;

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

@Service
public class TicketTriageService {

    private final ChatClient chatClient;

    public TicketTriageService(ChatClient.Builder builder) {
        this.chatClient = builder
            .defaultSystem("Gelen müşteri mesajlarını analiz et ve yalnızca istenen şemada döndür.")
            .build();
    }

    public TicketAnalysis analyze(String customerMessage) {
        return chatClient.prompt()
            .user(customerMessage)
            .call()
            .entity(TicketAnalysis.class);
    }
}
```

**Örnek Çıktı (JSON olarak REST'ten döndüğünde):**

```json
{
  "category": "FATURA",
  "urgency": 4,
  "sentiment": "OFKELI",
  "recommendedActions": [
    "Mükerrer çekim kaydını ödeme sağlayıcısından doğrula",
    "Otomatik iade talebi aç ve müşteriye SMS bildirimi gönder"
  ]
}
```

### 🧪 Mini Alıştırma
`ParameterizedTypeReference<List<ActionItem>>` kullanarak bir toplantı metninden sorumlu kişi, görev ve teslim tarihi listesi çıkaran bir endpoint yazın.

---

## Ders 1.5: Streaming (SSE) Yanıtlar ve Multimodal (Görsel Analiz) Ajan Yeteneği

### Dersin Hedefi
Kullanıcı bekleme süresini azaltmak için token-by-token akış (Server-Sent Events) uygulamak ve görsel (fatura/ekran görüntüsü) okuyabilen multimodal ajan geliştirmek.

### 💊 Hap Bilgiler
- **Algılanan Hız (TTFT):** 8 saniyelik bir yanıtı bekletmek yerine `.stream().content()` ile ilk token'ı 300 ms içinde göstermek kullanıcı deneyimini katlar.
- **Multimodal Kolaylığı:** `u.media(MimeTypeUtils.IMAGE_PNG, imageResource)` ile tek satırda görsel, PDF veya ses dosyası modele gönderilebilir (modelin multimodal desteği olması şartıyla, örn. `gpt-4o`, `gemini-2.5-flash`, `claude-sonnet`).

### 🛠️ Hands-On: SSE Streaming + Fatura Görseli Okuyan Ajan

```java
@RestController
@RequestMapping("/api/multimodal")
public class StreamAndVisionController {

    private final ChatClient chatClient;

    public StreamAndVisionController(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    // 1) Token-by-token SSE akışı
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamAnswer(@RequestParam String q) {
        return chatClient.prompt()
            .user(q)
            .stream()
            .content();
    }

    // 2) Yüklenen fiş/fatura görselinden yapısal veri çıkarma
    public record ReceiptData(String merchant, String date, double totalAmount, String currency) {}

    @PostMapping(value = "/analyze-receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReceiptData analyzeReceipt(@RequestParam("file") MultipartFile file) {
        return chatClient.prompt()
            .user(u -> u
                .text("Bu fiş görselinden mağaza adı, tarih, toplam tutar ve para birimini çıkar.")
                .media(MimeTypeUtils.parseMimeType(
                    file.getContentType() != null ? file.getContentType() : "image/png"
                ), file.getResource()))
            .call()
            .entity(ReceiptData.class);
    }
}
```

### 🧪 Mini Alıştırma
Bir hata ekranı görüntüsünü (`MultipartFile`) alıp hangi Spring Boot istisnasının (`Exception`) oluştuğunu ve çözüm önerisini döndüren `/api/multimodal/diagnose-screenshot` uç noktasını yazın.
