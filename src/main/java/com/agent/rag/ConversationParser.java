package com.agent.rag;

import com.agent.model.MemoryEntry;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses Conversation.md into structured MemoryEntry objects.
 *
 * Supported Conversation.md block format:
 *
 *   ## Task: <description>
 *   **Date:** <date>
 *   **Decision:** <text>
 *   **Mistake:** <text>
 *   **Constraint:** <text>
 *
 *   # Reflection
 *   - Mistake: <text>
 *   - Fix: <text>
 *   - Rule: <text>
 *
 *   ---
 */
@Component
public class ConversationParser {

    private static final Pattern TASK_PATTERN =
            Pattern.compile("^## Task:\\s*(.+)$", Pattern.MULTILINE);
    private static final Pattern DECISION_PATTERN =
            Pattern.compile("\\*\\*Decision:\\*\\*\\s*(.+)");
    private static final Pattern MISTAKE_PATTERN =
            Pattern.compile("\\*\\*Mistake:\\*\\*\\s*(.+)");
    private static final Pattern CONSTRAINT_PATTERN =
            Pattern.compile("\\*\\*Constraint:\\*\\*\\s*(.+)");
    private static final Pattern REFLECTION_MISTAKE_PATTERN =
            Pattern.compile("- Mistake:\\s*(.+)");
    private static final Pattern REFLECTION_FIX_PATTERN =
            Pattern.compile("- Fix:\\s*(.+)");
    private static final Pattern REFLECTION_RULE_PATTERN =
            Pattern.compile("- Rule:\\s*(.+)");

    /**
     * Parses the full Conversation.md content into a list of MemoryEntry objects.
     */
    public List<MemoryEntry> parse(String markdown) {
        List<MemoryEntry> entries = new ArrayList<>();

        // Split into blocks separated by "---"
        String[] blocks = markdown.split("---+");

        for (String block : blocks) {
            if (block.isBlank()) continue;

            String taskContext = extract(TASK_PATTERN, block).orElse("unknown task");

            extract(DECISION_PATTERN, block).ifPresent(decision ->
                    entries.add(new MemoryEntry("decision", taskContext, decision)));

            extract(MISTAKE_PATTERN, block).ifPresent(mistake ->
                    entries.add(new MemoryEntry("mistake", taskContext, mistake)));

            extract(CONSTRAINT_PATTERN, block).ifPresent(constraint ->
                    entries.add(new MemoryEntry("constraint", taskContext, constraint)));

            // Reflection section: extract mistake, fix, rule as separate entries
            if (block.contains("# Reflection")) {
                extract(REFLECTION_MISTAKE_PATTERN, block).ifPresent(m ->
                        entries.add(new MemoryEntry("reflection-mistake", taskContext, m)));

                extract(REFLECTION_FIX_PATTERN, block).ifPresent(f ->
                        entries.add(new MemoryEntry("reflection-fix", taskContext, f)));

                extract(REFLECTION_RULE_PATTERN, block).ifPresent(r ->
                        entries.add(new MemoryEntry("reflection-rule", taskContext, r)));
            }
        }

        return entries;
    }

    private java.util.Optional<String> extract(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? java.util.Optional.of(m.group(1).trim()) : java.util.Optional.empty();
    }
}
