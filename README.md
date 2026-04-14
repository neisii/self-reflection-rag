# Self-Reflection RAG Agent

A self-improving AI agent built with **Spring Boot 3**, **Spring AI**, and **PgVector**.

Each task execution retrieves relevant past decisions and mistakes from a vector store, injects them into the LLM prompt, then generates a structured reflection that is persisted and re-indexed — so the system gets smarter with every run.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.3 |
| AI Model | OpenAI GPT-4o-mini (via Spring AI) |
| Vector DB | PostgreSQL + pgvector |
| Build | Gradle (wrapper included) |

---

## Quick Start

### 1. Start PgVector

```bash
docker run -d \
  --name pgvector \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=agentdb \
  -p 5432:5432 \
  pgvector/pgvector:pg16
```

### 2. Run the Application

```bash
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home \
OPENAI_API_KEY="sk-..." \
./gradlew bootRun
```

On startup the app will:
- Create the `vector_store` table in PgVector automatically
- Parse `Conversation.md` and index all past memories

---

## API Endpoints

### POST `/api/agent/run`

Submit a task. The agent retrieves relevant past memories, injects them into the prompt, executes the task, then generates and stores a reflection.

**Request**

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"task": "Implement a secure payment API endpoint"}'
```

**Response**

```json
{
  "task": "Implement a secure payment API endpoint",
  "result": "Here is a secure payment endpoint implementation using Spring MVC...",
  "retrievedMemories": [
    "[CONSTRAINT] (context: Add external API integration for payment processing) Never hardcode secrets or API keys in source files; always use environment variables",
    "[REFLECTION-RULE] (context: Add external API integration for payment processing) All secrets must come from environment variables or a secrets manager — never from source code",
    "[MISTAKE] (context: Build a file upload service) Did not enforce file size limit, causing OOM on large uploads"
  ],
  "reflection": {
    "taskDescription": "Implement a secure payment API endpoint",
    "mistake": "None",
    "fix": "Continue using environment variables for all API keys and secrets",
    "rule": "Payment endpoints must always use HTTPS and validate all inputs before processing",
    "timestamp": "2026-04-14T12:11:00"
  }
}
```

**Fields**

| Field | Description |
|---|---|
| `task` | The original task submitted |
| `result` | LLM response, informed by past memory |
| `retrievedMemories` | Past decisions/mistakes injected into the prompt |
| `reflection.mistake` | What went wrong (or "None") |
| `reflection.fix` | How to prevent or improve it |
| `reflection.rule` | Persistent rule saved for future tasks |

**Error: empty task**

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"task": ""}'
```

```
HTTP 400 Bad Request
```

---

### POST `/api/agent/reindex`

Re-parses `Conversation.md` and re-indexes all entries into PgVector. Use this after manually editing the log file.

**Request**

```bash
curl -X POST http://localhost:8080/api/agent/reindex
```

**Response**

```
HTTP 200 OK

Re-indexing complete.
```

---

### GET `/api/agent/health`

Health check to verify the application is running.

**Request**

```bash
curl http://localhost:8080/api/agent/health
```

**Response**

```
HTTP 200 OK

Self-Reflection RAG agent is running.
```

---

## How the Self-Reflection Loop Works

```
POST /api/agent/run
        │
        ▼
MemoryRetriever ──── PgVector
        │            (past mistakes, constraints, rules — similarity search)
        ▼
AgentOrchestrator
        │  (injects retrieved memories into system prompt)
        ▼
OpenAI GPT-4o-mini
        │  (executes task with memory context)
        ▼
ReflectionService
        ├── appends structured block to Conversation.md
        └── indexes 3 new vectors into PgVector
                    │
                    ▼
           Next task is smarter automatically
```

After each run, `Conversation.md` grows with a new reflection block:

```markdown
## Task: Implement a secure payment API endpoint
**Date:** 2026-04-14 12:11

# Reflection
- Mistake: None
- Fix: Continue using environment variables for all API keys and secrets
- Rule: Payment endpoints must always use HTTPS and validate all inputs before processing

---
```

---

## Incremental Development Example

The agent is designed for **gradual software development** — building a system feature by feature, where lessons from each step automatically inform the next.

The following is a real scenario recorded in `Conversation.md` during actual use of this system.

### Scenario: Building a Payment Integration

**Step 1 — Implement a payment API**

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"task": "Implement a payment API with an external provider"}'
```

The vector store has no prior payment-related context. The agent answers from base knowledge and pre-seeded entries only. The reflection is generated and indexed:

```
Mistake: None
Fix: N/A
Rule: Always prioritize security and compliance in API integrations.
```

---

**Step 2 — Add Stripe SDK and configure the API key**

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"task": "Add Stripe SDK integration and configure the API key for the payment service"}'
```

The agent retrieves Step 1's rule alongside pre-seeded constraints about hardcoded secrets:

```json
"retrievedMemories": [
  "[REFLECTION-RULE] (context: Implement a payment API with an external provider) Always prioritize security and compliance in API integrations.",
  "[CONSTRAINT] (context: Add external API integration for payment processing) Never hardcode secrets or API keys in source files; always use environment variables"
]
```

The output handles API key configuration correctly — environment variables only, no hardcoding. Reflection:

```
Mistake: None
Fix: N/A
Rule: Always prioritize security by using environment variables for sensitive information in API integrations.
```

---

**Step 3 — Add detailed logging for Stripe requests**

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"task": "Add detailed logging for all Stripe payment requests and responses for debugging"}'
```

Three layers of rules are now retrieved, covering security, secrets, and compliance. Reflection:

```
Mistake: None
Fix: N/A
Rule: Always prioritize security and compliance when implementing logging for sensitive data.
```

---

**Step 4 — Add monitoring and alerting for failed payments**

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{"task": "Add monitoring and alerting for failed payment transactions"}'
```

With four layers of accumulated context, the agent's reflection goes beyond "None" for the first time — it proactively identifies a future improvement:

```
Mistake: None
Fix: Continue to refine failure criteria and alert thresholds based on ongoing analysis of transaction data.
Rule: Always prioritize security and compliance when handling sensitive data and implementing monitoring solutions.
```

The `Fix` field appearing with real content marks the point where the system transitions from **following rules** to **critiquing its own output**. That `Fix` entry is immediately indexed and will inform the next monitoring-related task automatically.

### Progression Summary

| Step | Task | Fix generated |
|---|---|---|
| 1 | Implement a payment API | N/A — no prior context |
| 2 | Add Stripe SDK + API key | N/A — rules applied correctly |
| 3 | Add detailed logging | N/A — rules applied correctly |
| 4 | Add monitoring & alerting | **Yes** — agent self-critiques for the first time |

The improvement is **observable** in two places: the `retrievedMemories` array grows richer with each run, and the `Fix` field transitions from `N/A` to a real recommendation as accumulated context reaches a threshold.

---

## Project Structure

```
src/main/java/com/agent/
├── config/
│   └── AppConfig.java            # ChatClient bean + startup indexing
├── model/
│   ├── AgentRequest.java         # { "task": "..." }
│   ├── AgentResponse.java        # task + result + memories + reflection
│   ├── MemoryEntry.java          # Parsed unit of past memory
│   └── ReflectionEntry.java      # Structured reflection with toMarkdown()
├── rag/
│   ├── ConversationParser.java   # Parses Conversation.md → List<MemoryEntry>
│   ├── MemoryIndexer.java        # Embeds + upserts into PgVector
│   └── MemoryRetriever.java      # Similarity search from PgVector
├── reflection/
│   └── ReflectionService.java    # LLM reflection → Conversation.md → PgVector
├── agent/
│   └── AgentOrchestrator.java    # Full loop: retrieve → execute → reflect
└── controller/
    └── AgentController.java      # REST endpoints
```

---

## Conversation.md Format

The agent reads and writes this format. You can seed it manually to give the agent initial knowledge.

```markdown
## Task: <description>
**Date:** YYYY-MM-DD HH:mm
**Decision:** <optional — a decision that was made>
**Mistake:** <optional — a mistake that occurred>
**Constraint:** <optional — a hard rule to follow>

# Reflection
- Mistake: <what went wrong, or "None">
- Fix: <how to improve>
- Rule: <persistent rule for future tasks>

---
```

Each block separated by `---` is parsed independently. All fields except `## Task:` are optional.

---

## Environment Variables

| Variable | Required | Description |
|---|---|---|
| `OPENAI_API_KEY` | Yes | OpenAI API key |
| `JAVA_HOME` | Yes (if not set) | Path to Java 21 JDK |

Database connection is configured in `src/main/resources/application.yml`. Defaults to `localhost:5432/agentdb` with user/password `postgres`.
