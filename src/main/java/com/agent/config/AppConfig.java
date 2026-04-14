package com.agent.config;

import com.agent.rag.MemoryIndexer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Application-level beans and startup behavior.
 */
@Configuration
public class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    /**
     * Configure the ChatClient with no default system prompt here —
     * the AgentOrchestrator injects context dynamically per request.
     */
    @Bean
    public ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    /**
     * On startup, index any existing Conversation.md entries into PgVector.
     * This ensures past memory is always available even after a restart.
     */
    @Bean
    public ApplicationRunner indexOnStartup(MemoryIndexer memoryIndexer) {
        return args -> {
            log.info("Indexing existing Conversation.md on startup...");
            memoryIndexer.indexAll();
        };
    }
}
