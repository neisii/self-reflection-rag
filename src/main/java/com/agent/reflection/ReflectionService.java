package com.agent.reflection;

import com.agent.model.MemoryEntry;
import com.agent.model.ReflectionEntry;
import com.agent.rag.MemoryIndexer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * After each agent task execution, generates a structured reflection,
 * appends it to Conversation.md, and re-indexes it in PgVector.
 */
@Service
public class ReflectionService {

    private static final Logger log = LoggerFactory.getLogger(ReflectionService.class);

    private static final String REFLECTION_PROMPT = """
            You just completed a task. Analyze the execution and generate a concise reflection.

            Task: {task}
            Result: {result}

            Respond in EXACTLY this format (no additional text):
            - Mistake: <what went wrong, or "None" if execution was clean>
            - Fix: <how to improve or prevent this issue>
            - Rule: <one persistent rule to follow in future tasks>
            """;

    private static final Pattern MISTAKE_PATTERN = Pattern.compile("- Mistake:\\s*(.+)");
    private static final Pattern FIX_PATTERN     = Pattern.compile("- Fix:\\s*(.+)");
    private static final Pattern RULE_PATTERN    = Pattern.compile("- Rule:\\s*(.+)");

    private final ChatClient chatClient;
    private final MemoryIndexer memoryIndexer;

    @Value("${agent.conversation-log-path}")
    private String conversationLogPath;

    public ReflectionService(ChatClient chatClient, MemoryIndexer memoryIndexer) {
        this.chatClient = chatClient;
        this.memoryIndexer = memoryIndexer;
    }

    /**
     * Generates a reflection for the completed task, persists it, and indexes it.
     */
    public ReflectionEntry reflect(String task, String result) {
        String prompt = REFLECTION_PROMPT
                .replace("{task}", task)
                .replace("{result}", result);

        String rawReflection = chatClient.prompt()
                .user(prompt)
                .call()
                .content();

        log.info("Raw reflection:\n{}", rawReflection);

        ReflectionEntry entry = parse(task, rawReflection);
        appendToLog(entry);
        indexReflection(task, entry);

        return entry;
    }

    private ReflectionEntry parse(String task, String raw) {
        String mistake = extractGroup(MISTAKE_PATTERN, raw, "Unable to determine");
        String fix     = extractGroup(FIX_PATTERN,     raw, "Review execution manually");
        String rule    = extractGroup(RULE_PATTERN,    raw, "No rule extracted");

        return new ReflectionEntry(task, mistake, fix, rule, LocalDateTime.now());
    }

    private void appendToLog(ReflectionEntry entry) {
        Path path = Path.of(conversationLogPath);
        try {
            Files.writeString(
                    path,
                    entry.toMarkdown() + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
            log.info("Appended reflection to {}", path.toAbsolutePath());
        } catch (IOException e) {
            log.error("Failed to append reflection to Conversation.md", e);
        }
    }

    private void indexReflection(String task, ReflectionEntry entry) {
        // Index each part of the reflection as its own memory entry
        if (!entry.mistake().equalsIgnoreCase("None")) {
            memoryIndexer.index(new MemoryEntry("reflection-mistake", task, entry.mistake()));
        }
        memoryIndexer.index(new MemoryEntry("reflection-fix",  task, entry.fix()));
        memoryIndexer.index(new MemoryEntry("reflection-rule", task, entry.rule()));
    }

    private String extractGroup(Pattern pattern, String text, String fallback) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group(1).trim() : fallback;
    }
}
