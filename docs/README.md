# promptcraft-distributed

Distributed rewrite of the PromptCraft monolith (repo `PromptCraft`, referred to here as **v1**).
A Lovable-style app builder: users create projects, chat with an AI that edits their files,
and preview the generated app running in Kubernetes.

This `docs/` folder is the **source of truth for context recovery**. If you are an agent
picking this up after a context reset, read in this order:

1. `README.md` (this file) — 60-second catch-up
2. `status.md` — what is done, what is next, open decisions
3. `architecture.md` — services, ports, data ownership, request flows
4. `conventions.md` — how code is organised and how to add things
5. `v1-vs-v2.md` — what changed from the monolith and why
6. `local-dev.md` — run commands, port-forwards, common failures

---

## 60-second catch-up

- **Monorepo of services**, each an independent Spring Boot app under its own folder.
- **Implemented:** `common-lib`, `account-service`, `workspace-service`, `intelligence-service`.
- **Generated but empty:** `config-service`, `discovery-service`, `api-gateway`, `intelligence-service`.
- **Ports:** account `9050` (context `/account`), workspace `9020` (`/workspace`).
- **Data:** `promptcraft_account` and `promptcraft_workspace` in one Postgres container but
  separate databases. Files in MinIO. Preview routes in Redis. Kafka not used yet.
- **Auth:** stateless JWT. Tokens are issued by account-service and validated by a filter in
  `common-lib` that every service loads through auto-configuration.
- **Response shape:** every response is wrapped in `ApiResponse` (`{ data, timeStamp, error }`).
- **Cross-service calls:** workspace calls account over HTTP (`RestClient`) and forwards the
  caller's JWT (`JwtForwardingInterceptor`).
- **Preview:** workspace claims an idle runner pod, mirrors project files from MinIO,
  runs `npm install` + Vite, then writes `route:<host>` → `<podIp>:5173` to Redis; the
  wildcard proxy reads that key.

## Module status

| Module | Status | Notes |
|---|---|---|
| `common-lib` | done | security, error handling, enums, shared DTOs, auto-config |
| `account-service` | done (v1 parity) | auth, users, plans, subscriptions, Stripe, internal user/plan API |
| `workspace-service` | done (v1 parity) | projects, files (MinIO), members/roles, plan-limited creation, preview deploy |
| `intelligence-service` | done (v1 parity) | streaming chat, read_files tool, chat events, token usage and daily limits |
| `api-gateway` | scaffold only | routing/JWT at the edge not implemented yet |
| `config-service` | scaffold only | config still local per service |
| `discovery-service` | scaffold only | no Eureka usage yet |

## Build and run (short version)

```bash
# per module
cd account-service && ./mvnw -q compile
cd account-service && ./mvnw spring-boot:run
```

Full details, databases, port-forwards and curl checks: `local-dev.md`.

## Non-negotiables

- Secrets never enter git. Real values live in the repo-root `.env` (gitignored) and are
  loaded with `spring.config.import: optional:file:../.env[.properties]`.
- Do not put `/api/v1` or the service context path in controller mappings. See `conventions.md`.
- Update `status.md` whenever a phase completes or a decision changes.
