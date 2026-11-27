package com.example.springaiagents.ch03;

import com.example.springaiagents.ch02.OrderTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class AgenticRetrievalTools {

    private final VectorStore vectorStore;

    public AgenticRetrievalTools(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Tool(description = "Şirket politikaları, iade kuralları ve SLA dokümanları içinde anlamsal arama yapar.")
    public String searchPolicyDocs(
        @ToolParam(description = "Arama için net anahtar kavramları içeren sorgu") String searchQuery,
        ToolContext toolContext
    ) {
        SearchRequest.Builder reqBuilder = SearchRequest.builder()
            .query(searchQuery)
            .topK(4)
            .similarityThreshold(0.55);

        if (toolContext != null && toolContext.getContext().get("tenantId") != null) {
            String tenantId = toolContext.getContext().get("tenantId").toString();
            FilterExpressionBuilder fb = new FilterExpressionBuilder();
            reqBuilder.filterExpression(fb.eq("tenantId", tenantId).build());
        }

        List<Document> docs = vectorStore.similaritySearch(reqBuilder.build());
        if (docs.isEmpty()) {
            return "İlgili politika dokümanı bulunamadı.";
        }
        return docs.stream()
            .map(d -> "[Kaynak: " + d.getMetadata().getOrDefault("source", "bilinmiyor") + "] " + d.getText())
            .collect(Collectors.joining("\n---\n"));
    }
}

@Service
class Chapter3RagService {

    private final VectorStore vectorStore;
    private final ChatClient classicRagClient;
    private final ChatClient agenticRagClient;

    Chapter3RagService(
        ChatClient.Builder builder,
        VectorStore vectorStore,
        AgenticRetrievalTools retrievalTools,
        OrderTools orderTools
    ) {
        this.vectorStore = vectorStore;

        this.classicRagClient = builder.clone()
            .defaultSystem("""
                Sen kurumsal bilgi bankası asistanısın.
                Yalnızca sağlanan bağlamdaki bilgileri kullanarak Türkçe yanıt ver.
                Bağlamda bilgi yoksa bunu açıkça belirt.
                """)
            .defaultAdvisors(
                QuestionAnswerAdvisor.builder(vectorStore)
                    .searchRequest(SearchRequest.builder().topK(4).similarityThreshold(0.55).build())
                    .build()
            )
            .build();

        this.agenticRagClient = builder.clone()
            .defaultSystem("""
                Sen akıllı bir müşteri operasyon ajanısın.
                - Politika sorularında `searchPolicyDocs` aracını kullan.
                - Sipariş sorularında `getOrderStatus` aracını kullan.
                - İkisini birden gerektiren sorularda iki aracı sırayla çağırıp birlikte değerlendir.
                """)
            .defaultTools(retrievalTools, orderTools)
            .build();
    }

    int seedPolicies() {
        List<Document> docs = KnowledgeBaseConfig.samplePolicyDocuments();
        vectorStore.add(docs);
        return docs.size();
    }

    String askClassicRag(String question) {
        return classicRagClient.prompt().user(question).call().content();
    }

    String askAgenticRag(String tenantId, String question) {
        return agenticRagClient.prompt()
            .user(question)
            .toolContext(Map.of("tenantId", tenantId))
            .call()
            .content();
    }
}

@RestController
@RequestMapping("/api/ch03")
class Chapter3Controller {

    private final Chapter3RagService ragService;

    Chapter3Controller(Chapter3RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/seed")
    public Map<String, Object> seed() {
        int count = ragService.seedPolicies();
        return Map.of("indexedDocuments", count);
    }

    @GetMapping("/rag")
    public String classicRag(@RequestParam String q) {
        return ragService.askClassicRag(q);
    }

    @GetMapping("/agentic-rag")
    public String agenticRag(
        @RequestHeader(value = "X-Tenant-Id", defaultValue = "acme-corp") String tenantId,
        @RequestParam String q
    ) {
        return ragService.askAgenticRag(tenantId, q);
    }
}
