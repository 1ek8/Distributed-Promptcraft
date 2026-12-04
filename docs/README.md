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
- **Implemented:** all seven modules — gateway, config, discovery, common-lib and the three services.
- **Ports:** gateway `8080` (the only public entry), account `9050`, workspace `9020`,
  intelligence `9030`, config `8888`, discovery `8761`.
- **Data:** `promptcraft_account`, `promptcraft_workspace` and `promptcraft_intelligence` in one
  Postgres container but separate databases. Files in MinIO. Preview routes in Redis. Kafka
  carries the file-write saga.
- **Auth:** stateless JWT. Account issues it, the gateway rejects bad tokens at the edge, and
  each service validates again.
- **Frontend:** separate repo (`project-companion`); it calls `VITE_API_URL`, defaulting to
  `http://localhost:8080/api/v1`.
- **Response shape:** every response is wrapped in `ApiResponse` (`{ data, timeStamp, error }`).
- **Cross-service calls:** by service name through Eureka (`lb://account-service`), with the
  caller's JWT forwarded (`JwtForwardingInterceptor`).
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
| `api-gateway` | done | routes `/api/v1/**`, edge JWT, CORS, request ids, SSE passthrough |
| `config-service` | done (dev) | serves `config-repo/`; replaceable by k8s ConfigMaps/Secrets |
| `discovery-service` | done (dev) | Eureka; replaced by Service DNS on Kubernetes |

## How a request flows

```
frontend :5173
      │
      ▼
:8080/api/v1/<service>/...   ← the only public port
      │  gateway: token check, CORS, X-Request-Id
      ▼
lb://<service>               ← name resolved through Eureka
      │
      ▼
service → its own database
```

Services fetch their YAML from `:8888` when they start.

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
