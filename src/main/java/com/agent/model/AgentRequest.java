package com.agent.model;

/**
 * Incoming task request from the user.
 */
public record AgentRequest(
        String task
) {}
