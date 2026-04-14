package com.agent.model;

/**
 * A structured piece of memory extracted from Conversation.md.
 * type is one of: "decision", "mistake", "constraint", "reflection"
 */
public record MemoryEntry(
        String type,
        String taskContext,
        String content
) {
    public String toText() {
        return "[%s] (context: %s) %s".formatted(type.toUpperCase(), taskContext, content);
    }
}
