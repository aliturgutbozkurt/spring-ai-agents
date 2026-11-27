# Bölüm 3: Vektör Veritabanları, RAG ve Agentic RAG

Büyük dil modelleri şirket içi dokümanlarınızı, güncel fiyat listenizi veya dün değişen politikalarınızı bilmez. Bu bölümde **PostgreSQL + pgvector** üzerinde vektör araması kuracak, doküman parçalama (ETL) hattı yazacak, klasik RAG'ı kuracak ve son derste bilgi kaynağını kendi seçen **Agentic RAG** mimarisine geçeceğiz.

---

## Ders 3.1: Embedding Nedir? PostgreSQL + `pgvector` ile Vektör Deposu Kurulumu

### Dersin Hedefi
Metinlerin anlamsal vektörlere (embedding) nasıl dönüştüğünü anlamak ve Spring AI `VectorStore` soyutlamasını `pgvector` ile ayağa kaldırmak.

### 💊 Hap Bilgiler
- **Anahtar Kelime Değil, Anlam:** Klasik `SQL LIKE '%iade%'` araması *"paramı geri istiyorum"* cümlesini bulamaz. Embedding modelleri benzer anlamlı cümleleri çok boyutlu uzayda birbirine yakın noktalara yerleştirir.
- **Yeni Veritabanına Gerek Yok:** Zaten PostgreSQL kullanıyorsanız **`pgvector`** eklentisiyle ilişkisel verilerinizle vektörlerinizi aynı veritabanında, ACID garantisiyle tutabilirsiniz.
- **Boyut (Dimensions) Uyumu:** Embedding modelinin boyutu (örn. OpenAI `text-embedding-3-small` = 1536, Ollama `nomic-embed-text` = 768) ile `pgvector` tablo boyutu birebir aynı olmalıdır.

### 🛠️ Hands-On: Docker `pgvector` ve Spring AI `VectorStore`

**1) Docker ile `pgvector` başlatma:**

```bash
docker run -d --name pgvector-db \
  -e POSTGRES_DB=agentdb \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=secret \
  -p 5432:5432 \
  pgvector/pgvector:pg16
```

**2) `pom.xml`:**

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-vector-store-pgvector</artifactId>
</dependency>
```

**3) `application.yml`:**

```yaml
spring:
  ai:
    openai:
      embedding:
        options:
          model: text-embedding-3-small
    vectorstore:
      pgvector:
        initialize-schema: true
        index-type: HNSW
        distance-type: COSINE_DISTANCE
        dimensions: 1536
```

**4) İlk Vektör Yazma ve Benzerlik Araması:**

```java
@Service
public class KnowledgeSeedService {

    private final VectorStore vectorStore;

    public KnowledgeSeedService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public void seed() {
        List<Document> docs = List.of(
            new Document("Dijital abonelikler ilk 14 gün içinde koşulsuz iade edilebilir.",
                Map.of("category", "IADE", "year", 2026)),
            new Document("Kurumsal paketlerde 7/24 öncelikli telefon desteği dahildir.",
                Map.of("category", "DESTEK", "year", 2026))
        );
        vectorStore.add(docs);
    }

    public List<Document> search(String query) {
        return vectorStore.similaritySearch(
            SearchRequest.builder()
                .query(query)
                .topK(3)
                .similarityThreshold(0.65)
                .build()
        );
    }
}
```

### 🧪 Mini Alıştırma
`seed()` metodunu çalıştırdıktan sonra `"Paramı geri alabilir miyim?"` sorgusuyla `search()` çağırın; metinde "para" kelimesi geçmediği halde iade dokümanının döndüğünü gözlemleyin.

---

## Ders 3.2: ETL Boru Hattı: PDF/Markdown Okuma, Parçalama ve İndeksleme

### Dersin Hedefi
Gerçek PDF ve Markdown dosyalarını Spring AI ETL bileşenleriyle (`DocumentReader` → `DocumentTransformer` → `DocumentWriter`) temiz parçalara (chunk) bölüp vektör deposuna aktarmak.

### 💊 Hap Bilgiler
- **Chunk Boyutu Sanatı:** Çok büyük parça (2000+ token) alakasız gürültü taşır; çok küçük parça (100 token) bağlamı kaybeder. Altın başlangıç: **400–800 token** ve **%10–15 örtüşme (overlap)**.
- **Metadata Altındır:** Her parçaya mutlaka `source`, `department`, `tenantId`, `updatedAt` gibi metadata ekleyin. Filtreleme ve kaynak gösterme (citation) buna dayanır.

### 🛠️ Hands-On: PDF İndeksleme ETL Servisi

**`pom.xml` ek bağımlılığı:**

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-pdf-document-reader</artifactId>
</dependency>
```

**`DocumentIngestionService.java`:**

```java
@Service
public class DocumentIngestionService {

    private final VectorStore vectorStore;

    public DocumentIngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public int ingestPdf(Resource pdfResource, String department, String tenantId) {
        // 1. EXTRACT: PDF'i sayfa bazlı oku
        PagePdfDocumentReader reader = new PagePdfDocumentReader(pdfResource);
        List<Document> rawDocs = reader.get();

        // 2. TRANSFORM: Token bazlı parçalara böl
        TokenTextSplitter splitter = new TokenTextSplitter(
            500,  // defaultChunkSize (token)
            150,  // minChunkSizeChars
            5,    // minChunkLengthToEmbed
            1000, // maxNumChunks
            true  // keepSeparator
        );
        List<Document> chunks = splitter.apply(rawDocs);

        // Her parçaya güvenli erişim için metadata ekle
        chunks.forEach(doc -> {
            doc.getMetadata().put("department", department);
            doc.getMetadata().put("tenantId", tenantId);
        });

        // 3. LOAD: Vektör deposuna yaz
        vectorStore.accept(chunks);
        return chunks.size();
    }
}
```

### 🧪 Mini Alıştırma
Aynı PDF'i ikinci kez yüklediğinizde mükerrer (duplicate) vektör oluşmaması için dosya SHA-256 hash'ini metadata'ya yazıp yükleme öncesi kontrol eden bir mekanizma tasarlayın.

---

## Ders 3.3: Klasik RAG: `QuestionAnswerAdvisor` ile Kurumsal Doküman Asistanı

### Dersin Hedefi
`QuestionAnswerAdvisor` kullanarak dakikalar içinde yalnızca kendi dokümanlarına dayanarak cevap veren ve halüsinasyon üretmeyen bir RAG asistanı oluşturmak.

### 💊 Hap Bilgiler
- **Halüsinasyon Freni:** System promptta açıkça *"Sadece sana verilen bağlamı kullan; bağlamda yoksa 'Bu bilgi dokümanlarda yer almıyor' de"* talimatını verin.
- **`similarityThreshold`:** Eşik değer (`0.65 - 0.75`) koymazsanız vektör veritabanı tamamen alakasız 5 dokümanı bile LLM'e gönderir ve modeli yanıltır.

### 🛠️ Hands-On: Kurumsal Bilgi Bankası Asistanı

```java
@Service
public class CorporateRagService {

    private final ChatClient ragChatClient;

    public CorporateRagService(ChatClient.Builder builder, VectorStore vectorStore) {
        SearchRequest searchDefaults = SearchRequest.builder()
            .topK(4)
            .similarityThreshold(0.68)
            .build();

        this.ragChatClient = builder
            .defaultSystem("""
                Sen kurumsal bilgi bankası asistanısın.
                Yalnızca sağlanan bağlamdaki bilgileri kullanarak Türkçe yanıt ver.
                Bağlamda bilgi yoksa tahmin yürütme ve bunu açıkça belirt.
                """)
            .defaultAdvisors(
                QuestionAnswerAdvisor.builder(vectorStore)
                    .searchRequest(searchDefaults)
                    .build()
            )
            .build();
    }

    public String ask(String question) {
        return ragChatClient.prompt()
            .user(question)
            .call()
            .content();
    }
}
```

### 🧪 Mini Alıştırma
`QuestionAnswerAdvisor`'ı `MessageChatMemoryAdvisor` ile birleştirerek kullanıcının doküman hakkında takip soruları ("Peki bunun süresi kaç gün?") sorabilmesini sağlayın.

---

## Ders 3.4: Gelişmiş RAG: `RetrievalAugmentationAdvisor`, Sorgu Yeniden Yazma ve Metadata Filtreleme

### Dersin Hedefi
Kullanıcının dağınık veya bağlama bağlı sorularını arama öncesi optimize etmek (`RewriteQueryTransformer`) ve çok kiracılı sistemlerde sıkı metadata filtresi uygulamak.

### 💊 Hap Bilgiler
- **Kullanıcı Sorgusu ≠ İyi Arama Sorgusu:** Kullanıcı *"Şu iade işi neydi ya?"* yazdığında bunu önce LLM ile *"Dijital abonelik iade koşulları ve süresi"* şeklinde yeniden yazmak (Query Rewriting) geri çağırma kalitesini %30+ artırır.
- **Sıkı İzolasyon:** Çok kiracılı (multi-tenant) bir SaaS'ta `tenantId == 'firma-A'` filtresini her zaman sunucu tarafında zorunlu kılın; asla sadece prompta güvenmeyin.

### 🛠️ Hands-On: Modüler RAG Boru Hattı

```java
@Service
public class AdvancedRagService {

    private final ChatClient chatClient;
    private final VectorStore vectorStore;
    private final ChatClient.Builder rewriteClientBuilder;

    public AdvancedRagService(ChatClient.Builder builder, VectorStore vectorStore) {
        this.chatClient = builder.build();
        this.vectorStore = vectorStore;
        this.rewriteClientBuilder = builder.clone();
    }

    public String askTenantAware(String tenantId, String department, String rawQuestion) {
        FilterExpressionBuilder fb = new FilterExpressionBuilder();
        var filter = fb.and(
            fb.eq("tenantId", tenantId),
            fb.eq("department", department)
        ).build();

        Advisor ragAdvisor = RetrievalAugmentationAdvisor.builder()
            .queryTransformers(
                RewriteQueryTransformer.builder()
                    .chatClientBuilder(rewriteClientBuilder)
                    .build()
            )
            .documentRetriever(
                VectorStoreDocumentRetriever.builder()
                    .vectorStore(vectorStore)
                    .topK(5)
                    .similarityThreshold(0.65)
                    .filterExpression(filter)
                    .build()
            )
            .build();

        return chatClient.prompt()
            .advisors(ragAdvisor)
            .user(rawQuestion)
            .call()
            .content();
    }
}
```

### 🧪 Mini Alıştırma
`allowEmptyContext(false)` veya özel bir `ContextualQueryAugmenter` ekleyerek hiçbir doküman eşleşmediğinde modelin standart bir fallback yanıtı vermesini sağlayın.

---

## Ders 3.5: Agentic RAG: Ajanın Bilgi Kaynağını ve Arama Stratejisini Kendi Seçmesi

### Dersin Hedefi
Her soruda körü körüne vektör araması yapan klasik RAG yerine, **hangi kaynaktan** (vektör DB, SQL veritabanı, canlı REST API) ve **kaç kez** bilgi çekeceğine kendisi karar veren **Agentic RAG** mimarisi kurmak.

### 💊 Hap Bilgiler
- **Klasik RAG Sınırı:** Kullanıcı *"Merhaba"* dediğinde bile vektör araması yapar; *"Geçen hafta çıkan yeni iade kuralı benim ORD-1042 siparişime uygulanır mı?"* gibi hem statik doküman hem canlı veri isteyen sorularda çuvallar.
- **Agentic RAG = RAG'ı Bir `@Tool` Olarak Sunmak:** Vektör deposunu bir araç (`searchPolicyDocs`) haline getirdiğinizde, ajan gerektiğinde önce politikayı okur, sonra `getOrderStatus` aracını çağırır ve ikisini sentezleyip doğru cevabı verir.

### 🛠️ Hands-On: Hibrit Agentic RAG Servisi

```java
@Component
public class AgenticRetrievalTools {

    private final VectorStore vectorStore;

    public AgenticRetrievalTools(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Tool(description = "Şirket politikaları, iade kuralları ve kullanım kılavuzları içinde anlamsal arama yapar.")
    public String searchPolicyDocs(
        @ToolParam(description = "Arama için net ve anahtar kavramları içeren sorgu") String searchQuery
    ) {
        List<Document> docs = vectorStore.similaritySearch(
            SearchRequest.builder().query(searchQuery).topK(4).similarityThreshold(0.65).build()
        );
        if (docs.isEmpty()) {
            return "İlgili politika dokümanı bulunamadı.";
        }
        return docs.stream()
            .map(d -> "[Kaynak: " + d.getMetadata().getOrDefault("source", "bilinmiyor") + "] " + d.getText())
            .collect(Collectors.joining("\n---\n"));
    }
}

@Service
public class AgenticRagOrchestrator {

    private final ChatClient agentClient;

    public AgenticRagOrchestrator(
        ChatClient.Builder builder,
        AgenticRetrievalTools retrievalTools,
        OrderTools orderTools
    ) {
        this.agentClient = builder
            .defaultSystem("""
                Sen akıllı bir müşteri operasyon ajanısın.
                - Politika/kural sorularında `searchPolicyDocs` aracını kullan.
                - Sipariş/kargo sorularında `getOrderStatus` aracını kullan.
                - Her ikisini birden gerektiren sorularda iki aracı sırayla çağırıp birlikte değerlendir.
                - Basit selamlaşmalarda gereksiz yere araç çağırma.
                """)
            .defaultTools(retrievalTools, orderTools)
            .build();
    }

    public String ask(String question) {
        return agentClient.prompt().user(question).call().content();
    }
}
```

### 🧪 Mini Alıştırma
Ajanınıza şu soruyu sorun ve hangi araçları hangi sırayla çağırdığını loglardan izleyin: *"ORD-1042 siparişim kargoda görünüyor, şirket politikanıza göre yine de iptal edebilir miyim?"*
