package com.agent.controller;

import com.agent.agent.AgentOrchestrator;
import com.agent.model.AgentRequest;
import com.agent.model.AgentResponse;
import com.agent.rag.MemoryIndexer;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST API entry point for the Self-Reflection RAG agent.
 */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final AgentOrchestrator orchestrator;
    private final MemoryIndexer memoryIndexer;

    public AgentController(AgentOrchestrator orchestrator, MemoryIndexer memoryIndexer) {
        this.orchestrator = orchestrator;
        this.memoryIndexer = memoryIndexer;
    }

    /**
     * Submit a task for execution with memory-augmented context.
     *
     * POST /api/agent/run
     * { "task": "Implement a login endpoint using Spring Security" }
     */
    @PostMapping("/run")
    public ResponseEntity<AgentResponse> run(@RequestBody AgentRequest request) {
        if (request.task() == null || request.task().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        AgentResponse response = orchestrator.execute(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Manually trigger re-indexing of the full Conversation.md.
     * Useful after manually editing the log file.
     *
     * POST /api/agent/reindex
     */
    @PostMapping("/reindex")
    public ResponseEntity<String> reindex() {
        memoryIndexer.indexAll();
        return ResponseEntity.ok("Re-indexing complete.");
    }

    /**
     * Health check.
     *
     * GET /api/agent/health
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Self-Reflection RAG agent is running.");
    }
}
