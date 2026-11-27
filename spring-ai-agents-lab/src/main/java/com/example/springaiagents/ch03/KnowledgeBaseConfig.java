package com.example.springaiagents.ch03;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

@Configuration
public class KnowledgeBaseConfig {

    @Bean
    VectorStore simpleVectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }

    public static List<Document> samplePolicyDocuments() {
        return List.of(
            new Document(
                "Dijital abonelikler ilk 14 gün içinde koşulsuz olarak iade edilebilir. Kargoya verilmiş fiziksel siparişler teslimat sonrası 14 gün içinde iade koduyla geri gönderilebilir.",
                Map.of("source", "iade-politikasi-2026.pdf", "department", "DESTEK", "tenantId", "acme-corp")
            ),
            new Document(
                "1000 TL ve üzerindeki tüm para iadesi talepleri finans operatörünün manuel onayına tabidir ve 2 iş günü içinde sonuçlanır.",
                Map.of("source", "finans-onay-kurallari.pdf", "department", "DESTEK", "tenantId", "acme-corp")
            ),
            new Document(
                "Kurumsal paket müşterilerine 7/24 öncelikli telefon desteği ve özel müşteri temsilcisi atanır.",
                Map.of("source", "kurumsal-sla.pdf", "department", "SATIS", "tenantId", "acme-corp")
            )
        );
    }
}
