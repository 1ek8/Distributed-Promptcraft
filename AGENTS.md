# AGENTS.md

Guidance for coding agents working in this repository.

## What this repo is

Microservice rewrite of the PromptCraft monolith. The monolith (`~/Desktop/Projects/promptcraft`)
is the behavioural reference and is still runnable.

## Read first (context recovery)

1. `docs/README.md` — 60-second catch-up and module status
2. `docs/status.md` — done / next / decisions / known gaps
3. `docs/architecture.md` — services, ports, data ownership, request flows
4. `docs/conventions.md` — package layout, how to add endpoints/services
5. `docs/v1-vs-v2.md` — what changed from the monolith and why
6. `docs/local-dev.md` — run commands, port-forwards, common failures

## Commands

```bash
cd common-lib        && ./mvnw -q install -DskipTests   # after changing the library
cd account-service   && ./mvnw -q compile
cd workspace-service && ./mvnw -q compile

./mvnw spring-boot:run     # account :9050/account, workspace :9020/workspace
```

Infrastructure needs Docker (`docker start pgvector-db-promptcraft minio-promptcraft`).
Preview work needs the kind cluster plus `kubectl port-forward` for Redis (`6379`) and the proxy (`8090`).

## Rules

- Never commit secrets. Real values live in the gitignored repo-root `.env`.
- Do not put `/api/v1` or the service context path inside controller mappings.
- One logical change per commit; subject + 2-3 lines of human body text.
- Compile (and where possible run + curl) before committing.
- Update `docs/status.md` when a phase completes or a decision changes.
