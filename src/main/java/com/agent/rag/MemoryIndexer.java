package com.agent.rag;

import com.agent.model.MemoryEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Reads Conversation.md, parses it, converts each MemoryEntry into
 * a vector embedding, and upserts into PgVector.
 */
@Component
public class MemoryIndexer {

    private static final Logger log = LoggerFactory.getLogger(MemoryIndexer.class);

    private final ConversationParser parser;
    private final VectorStore vectorStore;

    @Value("${agent.conversation-log-path}")
    private String conversationLogPath;

    public MemoryIndexer(ConversationParser parser, VectorStore vectorStore) {
        this.parser = parser;
        this.vectorStore = vectorStore;
    }

    /**
     * Reads Conversation.md and indexes all memory entries into PgVector.
     * Safe to call on startup or after appending new reflections.
     */
    public void indexAll() {
        Path path = Path.of(conversationLogPath);
        if (!Files.exists(path)) {
            log.info("No Conversation.md found at {}. Skipping indexing.", path.toAbsolutePath());
            return;
        }

        String markdown;
        try {
            markdown = Files.readString(path);
        } catch (IOException e) {
            log.error("Failed to read Conversation.md", e);
            return;
        }

        List<MemoryEntry> entries = parser.parse(markdown);
        if (entries.isEmpty()) {
            log.info("No memory entries found in Conversation.md.");
            return;
        }

        List<Document> documents = entries.stream()
                .map(entry -> Document.builder()
                        .text(entry.toText())
                        .metadata("type", entry.type())
                        .metadata("taskContext", entry.taskContext())
                        .build()
                )
                .toList();

        vectorStore.add(documents);
        log.info("Indexed {} memory entries into PgVector.", documents.size());
    }

    /**
     * Indexes a single MemoryEntry (used after generating a new reflection).
     */
    public void index(MemoryEntry entry) {
        Document doc = Document.builder()
                .text(entry.toText())
                .metadata("type", entry.type())
                .metadata("taskContext", entry.taskContext())
                .build();
        vectorStore.add(List.of(doc));
        log.info("Indexed new memory entry: [{}] {}", entry.type(), entry.content());
    }
}
