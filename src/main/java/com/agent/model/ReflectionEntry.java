package com.agent.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * A structured reflection generated after task execution.
 */
public record ReflectionEntry(
        String taskDescription,
        String mistake,
        String fix,
        String rule,
        LocalDateTime timestamp
) {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * Renders as the canonical Conversation.md block format.
     */
    public String toMarkdown() {
        return """
                ## Task: %s
                **Date:** %s

                # Reflection
                - Mistake: %s
                - Fix: %s
                - Rule: %s

                ---
                """.formatted(taskDescription, timestamp.format(FMT), mistake, fix, rule);
    }
}
