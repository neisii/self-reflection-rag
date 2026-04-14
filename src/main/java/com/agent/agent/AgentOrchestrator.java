package com.agent.agent;

import com.agent.model.AgentRequest;
import com.agent.model.AgentResponse;
import com.agent.model.ReflectionEntry;
import com.agent.rag.MemoryRetriever;
import com.agent.reflection.ReflectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Core orchestration loop:
 *  1. Retrieve relevant past memories
 *  2. Inject them into the system prompt
 *  3. Execute the task via LLM
 *  4. Generate and store a reflection
 *  5. Return the full result
 */
@Service
public class AgentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrator.class);

    private static final String SYSTEM_PROMPT_TEMPLATE = """
            You are an expert AI assistant with memory of past decisions and mistakes.

            You MUST follow past project rules before answering.

            Relevant past decisions and lessons learned:
            {retrieved_context}

            Guidelines:
            - If a past mistake is relevant, begin your response by acknowledging it: state which past mistake applies and explicitly explain how your current answer corrects or avoids it.
            - If a constraint or rule applies, honor it without exception.
            - If no past context is relevant, use your best judgment.
            - Prioritize safety and correctness over speed.
            """;

    private final ChatClient chatClient;
    private final MemoryRetriever memoryRetriever;
    private final ReflectionService reflectionService;

    public AgentOrchestrator(
            ChatClient chatClient,
            MemoryRetriever memoryRetriever,
            ReflectionService reflectionService
    ) {
        this.chatClient = chatClient;
        this.memoryRetriever = memoryRetriever;
        this.reflectionService = reflectionService;
    }

    /**
     * Execute the full self-reflection agent loop for a given task.
     */
    public AgentResponse execute(AgentRequest request) {
        String task = request.task();
        log.info("Received task: {}", task);

        // Step 1: Retrieve similar past memories
        List<String> memories = memoryRetriever.retrieve(task);
        String retrievedContext = formatMemories(memories);
        log.info("Injecting {} memories into system prompt.", memories.size());

        // Step 2: Build system prompt with past context
        String systemPrompt = SYSTEM_PROMPT_TEMPLATE.replace("{retrieved_context}", retrievedContext);

        // Step 3: Execute task via LLM
        String result = chatClient.prompt()
                .system(systemPrompt)
                .user(task)
                .call()
                .content();

        log.info("Task result: {}", result);

        // Step 4: Generate reflection and persist it
        ReflectionEntry reflection = reflectionService.reflect(task, result);

        return new AgentResponse(task, result, memories, reflection);
    }

    private String formatMemories(List<String> memories) {
        if (memories.isEmpty()) {
            return "(No relevant past memories found — proceeding without prior context.)";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < memories.size(); i++) {
            sb.append("%d. %s%n".formatted(i + 1, memories.get(i)));
        }
        return sb.toString();
    }
}
