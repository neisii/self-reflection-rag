package com.agent.model;

import java.util.List;

/**
 * Result returned to the user after agent execution.
 */
public record AgentResponse(
        String task,
        String result,
        List<String> retrievedMemories,
        ReflectionEntry reflection
) {}
