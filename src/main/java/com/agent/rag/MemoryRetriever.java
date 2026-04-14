package com.agent.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Retrieves past memories from PgVector that are semantically similar
 * to the current task query.
 *
 * Prioritizes mistakes and constraints over generic decisions.
 */
@Component
public class MemoryRetriever {

    private static final Logger log = LoggerFactory.getLogger(MemoryRetriever.class);

    private final VectorStore vectorStore;

    @Value("${agent.memory.top-k:5}")
    private int topK;

    public MemoryRetriever(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Returns the top-K most relevant memory snippets for a given task query.
     */
    public List<String> retrieve(String taskQuery) {
        List<Document> results = vectorStore.similaritySearch(
                SearchRequest.builder().query(taskQuery).topK(topK).build()
        );

        List<String> memories = results.stream()
                .map(Document::getText)
                .toList();

        log.info("Retrieved {} memories for task: {}", memories.size(), taskQuery);
        return memories;
    }

    /**
     * Retrieves memories filtered to only mistakes and constraints.
     * Useful for safety-critical injections.
     */
    public List<String> retrieveConstraintsAndMistakes(String taskQuery) {
        List<Document> results = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(taskQuery)
                        .topK(topK * 2)  // over-fetch, then filter
                        .filterExpression("type in ['mistake','constraint','reflection-mistake','reflection-rule']")
                        .build()
        );

        return results.stream()
                .map(Document::getText)
                .limit(topK)
                .toList();
    }
}
