# Spring AI Agents Lab — Çalıştırılabilir Hands-On Projesi

Kitaptaki **5 bölümün tamamını** kapsayan, **Java 21 + Spring Boot 3.4.5 + Spring AI 1.0.0** ile hazırlanmış çalıştırılabilir Maven projesidir.

## Hızlı Başlangıç

```bash
export OPENAI_API_KEY="sk-..."
mvn spring-boot:run
```

> Uygulama `http://localhost:8080` portunda ayağa kalkar. Çevrimdışı birim testleri için API anahtarı gerekmez: `mvn test`.

## Bölüm Bazlı Test Komutları (`curl`)

### Bölüm 1 — Temeller, Yapısal Çıktı ve Streaming
```bash
# Temel ChatClient
curl -G "http://localhost:8080/api/ch01/chat" --data-urlencode "q=Spring AI nedir?"

# Yapısal Çıktı (Java record JSON)
curl -X POST http://localhost:8080/api/ch01/triage \
  -H "Content-Type: text/plain" \
  -d "Kartımdan iki kez çekim yapılmış, acil iade istiyorum!"

# SSE Streaming
curl -N -G "http://localhost:8080/api/ch01/stream" --data-urlencode "q=AI ajanı nedir?"
```

### Bölüm 2 — `@Tool`, `ToolContext`, `ChatMemory` ve `TokenAuditAdvisor`
```bash
curl -X POST http://localhost:8080/api/ch02/chat/oturum-1 \
  -H "X-User-Id: user-42" \
  -d "ORD-1042 siparişim nerede ve güncel bakiyem ne kadar?"
```

### Bölüm 3 — Vektör Deposu, Klasik RAG ve Agentic RAG
```bash
# 1) Örnek şirket politikalarını vektör deposuna yükle
curl -X POST http://localhost:8080/api/ch03/seed

# 2) Klasik RAG
curl -G "http://localhost:8080/api/ch03/rag" --data-urlencode "q=Dijital abonelik iade süresi kaç gün?"

# 3) Agentic RAG (Politika + Canlı Sipariş API sentezi)
curl -G "http://localhost:8080/api/ch03/agentic-rag" \
  -H "X-Tenant-Id: acme-corp" \
  --data-urlencode "q=ORD-1042 siparişim kargoda görünüyor, iade politikanıza göre geri gönderebilir miyim?"
```

### Bölüm 4 — Ajan İş Akışı Desenleri (Routing, Virtual Threads, Orchestrator, Optimizer)
```bash
# Routing
curl -X POST http://localhost:8080/api/ch04/route -d "Faturamda KDV tutarı yanlış görünüyor."

# Paralel Kod Denetimi (Java 21 Virtual Threads)
curl -X POST http://localhost:8080/api/ch04/parallel-audit \
  -d 'String sql = "SELECT * FROM users WHERE id = " + userId;'

# Orkestratör-İşçi
curl -X POST http://localhost:8080/api/ch04/orchestrate \
  -d "Yeni bir B2B SaaS ürünü için lansman planı çıkar."
```

### Bölüm 5 — Kurumsal Bitirme Projesi (Guardrails + PII + Human-in-the-Loop + Actuator)
```bash
# Uçtan uca ajan çağrısı
curl -X POST http://localhost:8080/api/v1/agent/chat \
  -H "Content-Type: application/json" \
  -H "X-Tenant-Id: acme-corp" \
  -H "X-User-Id: user-42" \
  -d '{"sessionId":"s-1","message":"ORD-1043 için 1500 TL iade talebi açar mısın?"}'

# Onay bekleyen talepleri listele ve onayla
curl http://localhost:8080/api/v1/agent/approvals
curl -X POST http://localhost:8080/api/v1/agent/approvals/<TICKET_ID>/approve

# Micrometer / Prometheus AI metrikleri
curl http://localhost:8080/actuator/metrics
```
