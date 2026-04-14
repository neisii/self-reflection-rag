# Self-Reflection RAG — Setup Guide

## Prerequisites

- Java 21+ (`brew install openjdk@21`)
- Docker (for PostgreSQL + pgvector)
- OpenAI API key

---

## 1. Start PostgreSQL with pgvector

```bash
docker run -d \
  --name pgvector \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=agentdb \
  -p 5432:5432 \
  pgvector/pgvector:pg16
```

Verify it's running:
```bash
docker ps | grep pgvector
```

The `spring.ai.vectorstore.pgvector.initialize-schema: true` setting in `application.yml` will automatically create the required `vector_store` table on first startup. No manual SQL needed.

---

## 2. Set Your OpenAI API Key

```bash
export OPENAI_API_KEY=sk-...your-key-here...
```

Or add it to a `.env` file (not committed to git):
```
OPENAI_API_KEY=sk-...
```

---

## 3. Build and Run

```bash
./gradlew bootRun
```

The application will:
1. Connect to PgVector and create the schema
2. Read `Conversation.md` and index all past memories
3. Start the HTTP server on port 8080

---

## 4. Send a Task

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"task": "Implement a secure payment API endpoint"}'
```

**Response structure:**
```json
{
  "task": "Implement a secure payment API endpoint",
  "result": "Here is the implementation...",
  "retrievedMemories": [
    "[CONSTRAINT] (context: Add external API integration...) Never hardcode secrets...",
    "[REFLECTION-RULE] (context: Add external API integration...) All secrets must come from environment variables..."
  ],
  "reflection": {
    "taskDescription": "Implement a secure payment API endpoint",
    "mistake": "None",
    "fix": "Continue using environment variables for API keys",
    "rule": "Payment endpoints must always use HTTPS and validate all inputs",
    "timestamp": "2025-01-16T10:30:00"
  }
}
```

---

## 5. Observe the Self-Learning Loop

After each run, open `Conversation.md` — a new reflection block is appended:

```markdown
## Task: Implement a secure payment API endpoint
**Date:** 2025-01-16 10:30

# Reflection
- Mistake: None
- Fix: Continue using environment variables for API keys
- Rule: Payment endpoints must always use HTTPS and validate all inputs

---
```

The next time you run a related task, the system will retrieve this reflection and inject it into the prompt automatically.

---

## 6. Other Endpoints

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/agent/run` | Execute a task with memory-augmented context |
| `POST` | `/api/agent/reindex` | Re-index `Conversation.md` (after manual edits) |
| `GET`  | `/api/agent/health` | Health check |

---

## Project Structure

```
src/main/java/com/agent/
├── config/
│   └── AppConfig.java           # ChatClient bean + startup indexing
├── model/
│   ├── AgentRequest.java        # Input record
│   ├── AgentResponse.java       # Output record
│   ├── MemoryEntry.java         # Parsed memory unit
│   └── ReflectionEntry.java     # Structured reflection
├── rag/
│   ├── ConversationParser.java  # Parses Conversation.md → MemoryEntry list
│   ├── MemoryIndexer.java       # Embeds + stores in PgVector
│   └── MemoryRetriever.java     # Similarity search from PgVector
├── reflection/
│   └── ReflectionService.java  # Generates + persists reflection after each run
├── agent/
│   └── AgentOrchestrator.java  # Retrieves memory → injects → executes → reflects
└── controller/
    └── AgentController.java    # REST API
```

---

## How the Self-Reflection Loop Works

```
User Task
    │
    ▼
MemoryRetriever ──── PgVector ─── (past mistakes, constraints, rules)
    │
    ▼
AgentOrchestrator (injects retrieved memory into system prompt)
    │
    ▼
OpenAI GPT-4o-mini (executes task with memory context)
    │
    ▼
ReflectionService (generates structured reflection)
    │
    ├──► Appends to Conversation.md
    └──► Indexes into PgVector
              │
              ▼
         Future tasks improve automatically
```

---

## Troubleshooting

**PgVector connection refused:**
```bash
docker start pgvector
```

**OpenAI API error:**
Check your `OPENAI_API_KEY` is exported in the same shell where you run `./gradlew bootRun`.

**No memories retrieved:**
The vector store is empty on first run. After a few task executions, past context will accumulate and retrieval will activate.
