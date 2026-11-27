# Spring AI ile Yapay Zekâ Ajanları (AI Agents) Geliştirme

> **Java & Spring Boot Geliştiricileri için Hap Bilgiler ve Bol Hands-On Örnekli Pratik El Kitabı**
>
> **5 Bölüm • 25 Ders • Java 21 • Spring Boot 3.4+ • Spring AI 1.0+**

---

## Bu Kitap Kimler İçin?

Python ekosistemine geçmeden, kurumsal Java ve Spring Boot bilgi birikimiyle **üretim kalitesinde (production-grade) Yapay Zekâ Ajanları** geliştirmek isteyen yazılım mühendisleri, mimarlar ve teknik liderler için hazırlanmıştır.

Her ders üç temel yapı taşıyla ilerler:
1. **💊 Hap Bilgiler:** Gereksiz teoriden arındırılmış, doğrudan akılda kalan mimari özetler ve yaygın tuzaklar.
2. **🛠️ Hands-On Kod Örnekleri:** Kopyala-çalıştır kalitesinde Java 21, Spring Boot ve Spring AI kodları, `application.yml` yapılandırmaları ve `curl` testleri.
3. **🧪 Mini Alıştırma:** Öğrenilen kavramı pekiştiren kısa pratik görev.

---

## Ön Gereksinimler ve Hızlı Kurulum

- **Java:** JDK 21+ (`java -version`)
- **Build Aracı:** Maven 3.9+ veya Gradle 8.10+
- **LLM Sağlayıcı:** OpenAI API anahtarı (`OPENAI_API_KEY`), Anthropic (`ANTHROPIC_API_KEY`) veya tamamen ücretsiz yerel çalışma için **Ollama** (`ollama run llama3.2` / `qwen2.5`)
- **Veritabanı (Bölüm 3 için):** Docker üzerinde PostgreSQL + `pgvector`

```bash
# Yerel ve ücretsiz başlamak isteyenler için Ollama kurulumu:
brew install ollama
ollama serve
ollama pull qwen2.5:7b
ollama pull nomic-embed-text
```

---

## Kitap İçindekiler (5 Bölüm • 25 Ders)

### [Bölüm 1 — Spring AI Temelleri ve Akıllı İstemci Mimarisi](./bolum-01-temeller-ve-chatclient.md)
- **Ders 1.1:** AI Ajanı Nedir? Spring AI Neden Kurumsal Java İçin Doğru Seçim?
- **Ders 1.2:** İlk Spring AI Projesi: `ChatClient` Akıcı (Fluent) API ve Çoklu Model Geçişi
- **Ders 1.3:** Prompt Mühendisliği, `PromptTemplate` ve Rol Hiyerarşisi (`system` / `user`)
- **Ders 1.4:** Yapısal Çıktılar (Structured Output): LLM Yanıtını Java `record` Nesnesine Dönüştürme
- **Ders 1.5:** Streaming (SSE) Yanıtlar ve Multimodal (Görsel Analiz) Ajan Yeteneği

### [Bölüm 2 — Araç Kullanımı (`@Tool`), Bellek ve Advisor Mimarisi](./bolum-02-arac-kullanimi-ve-bellek.md)
- **Ders 2.1:** LLM'e El ve Ayak Vermek: `@Tool` ve `@ToolParam` ile Fonksiyon Çağırma
- **Ders 2.2:** Dinamik ve Bağlam Farkındalıklı Araçlar (`ToolContext` & Harici REST API Entegrasyonu)
- **Ders 2.3:** Kısa Süreli Bellek: `ChatMemory` ve `MessageChatMemoryAdvisor` ile Sohbet Sürekliliği
- **Ders 2.4:** Kalıcı Bellek (JDBC / PostgreSQL) ve Oturum İzolasyonu (`CONVERSATION_ID`)
- **Ders 2.5:** Özel `CallAdvisor` Yazmak: Loglama, Maliyet Takibi ve Yeniden Deneme (Retry)

### [Bölüm 3 — Vektör Veritabanları, RAG ve Agentic RAG](./bolum-03-rag-ve-agentic-rag.md)
- **Ders 3.1:** Embedding Nedir? PostgreSQL + `pgvector` ile Vektör Deposu Kurulumu
- **Ders 3.2:** ETL Boru Hattı: PDF/Markdown Okuma, Parçalama (`TokenTextSplitter`) ve İndeksleme
- **Ders 3.3:** Klasik RAG: `QuestionAnswerAdvisor` ile Kurumsal Doküman Asistanı
- **Ders 3.4:** Gelişmiş RAG: `RetrievalAugmentationAdvisor`, Sorgu Yeniden Yazma ve Metadata Filtreleme
- **Ders 3.5:** Agentic RAG: Ajanın Bilgi Kaynağını ve Arama Stratejisini Kendi Seçmesi

### [Bölüm 4 — Ajan İş Akışı Desenleri, Çoklu Ajanlar ve MCP](./bolum-04-ajan-desenleri-ve-mcp.md)
- **Ders 4.1:** Zincirleme (Prompt Chaining) ve Yönlendirme (Routing) Ajan Desenleri
- **Ders 4.2:** Paralelleştirme (Parallelization) ve Java 21 Virtual Threads ile Yüksek Eşzamanlılık
- **Ders 4.3:** Orkestratör-İşçi (Orchestrator-Workers) Çoklu Ajan Mimarisi
- **Ders 4.4:** Değerlendirici-İyileştirici (Evaluator-Optimizer) Döngüsü ile Kendi Kendini Düzelten Ajan
- **Ders 4.5:** MCP (Model Context Protocol): Spring AI ile MCP Server ve MCP Client Geliştirme

### [Bölüm 5 — Üretim Ortamı, Güvenlik, Değerlendirme ve Bitirme Projesi](./bolum-05-uretim-guvenlik-ve-degerlendirme.md)
- **Ders 5.1:** Guardrails ve Güvenlik: Prompt Injection Koruması, PII Maskeleme ve Yetki Sınırları
- **Ders 5.2:** Human-in-the-Loop (İnsan Onaylı) Kritik Aksiyon Mimarisi
- **Ders 5.3:** Gözlemlenebilirlik: Micrometer, OpenTelemetry, Token Maliyeti ve Gecikme İzleme
- **Ders 5.4:** Ajanları Test Etmek: `RelevancyEvaluator`, `FactCheckingEvaluator` ve Regresyon Testleri
- **Ders 5.5:** Bitirme Projesi: Uçtan Uca Kurumsal Müşteri Destek ve Operasyon Ajanı

---

## Tüm Kitap (Tek Dosya PDF)

Tüm 5 bölümün derlenmiş baskı sürümü: **[Spring-AI-ile-Agents-Gelistirme-Kitabi.pdf](./Spring-AI-ile-Agents-Gelistirme-Kitabi.pdf)**

## Çalıştırılabilir Hands-On Projesi (Maven + Spring Boot 3.4 + Spring AI 1.0)

Tüm 5 bölümün derlenebilir ve test edilmiş Java 21 kodları: **[spring-ai-agents-lab/](./spring-ai-agents-lab/)**

```bash
cd spring-ai-agents-lab
mvn test
export OPENAI_API_KEY="sk-..."
mvn spring-boot:run
```
