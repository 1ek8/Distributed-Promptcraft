# v1 (monolith) vs v2 (services)

v1 lives at `~/Desktop/Projects/promptcraft` and still runs. It is the behavioural reference:
when in doubt about what an endpoint should return, check v1.

## Structural difference

| | v1 | v2 |
|---|---|---|
| Shape | one Spring Boot app | one app per bounded context |
| Packages | `com.promptcraft.promptcraft.*` | `com.promptcraft.<service>.*` |
| Database | one database (`pgvector-test`) | one database per service |
| Auth | filter inside the app | same filter, shipped by `common-lib` and auto-configured |
| Endpoints | `/api/auth/**`, `/api/projects/**`, `/api/chat/**` | service-local (`/auth`, `/projects`); gateway will add `/api/v1/<service>` |
| Users | `User` entity everywhere | account only; other services store `userId` |
| Project ownership | `ProjectParticipant` → `User` relation | `ProjectMember` with `ProjectMemberId(projectId, userId)` |
| Project limits | `SubscriptionServiceImpl.canCreateNewProject()` inside the app, using `ParticipantRepository` | account returns the plan; workspace counts projects and enforces |
| Config | `application.yaml` in the app | per-service yaml now; config-server later |
| Discovery | none | none yet (Eureka module exists, unused) |
| Events | none | none yet (Kafka planned for file writes) |

## Per-domain differences

### Auth
- v1: `AuthUtil.generateAccessToken(User)` — coupled to the entity.
- v2: `AuthUtil.generateAccessToken(JwtUserPrincipal)` — the library cannot depend on a service entity.
- v2 also fixed `GET /me`, which in v1 returned user `1` for everyone.

### User/profile DTO
- v1 returned `{"Id": null, ...}` because MapStruct could not map the capital-`I` record component.
- v2 renames it to `id`, which is also what the React frontend already expected.

### Billing
- Same entities and Stripe flow, copied from v1.
- New: `PlanDto` in common-lib and `GET /internal/v1/billing/current-plan`, so limits can be
  consumed by another service.
- v1's project-limit method was removed; that logic does not belong to account.

### Projects
- `ProjectParticipant` became `ProjectMember`; the `User` relation became a raw `userId`.
- Role is stored as a string (`OWNER`/`EDITOR`/`VIEWER`) instead of an ordinal.
- Plan check moved from local logic to an HTTP call to account.
- Project creation now copies the starter template (same as v1) — but the template's presence
  is an infrastructure prerequisite (`starter` bucket in MinIO).

### Files
- Same model: metadata in Postgres (`project_files`), bodies in MinIO (`projects/<id>/<path>`).
- Same endpoints, but protected by `@PreAuthorize("@security.canViewProject(#projectId)")`
  (v1 had no authorization on file reads — a leak we fixed in v1 then carried over).

### Preview / deploy
- Same pod-claiming approach and Redis routing as v1's final state.
- Improvements carried over: waits for Vite to answer, starts it with `setsid` so it survives the
  exec session, registers the route with a 6h TTL.
- New: namespace, preview domain and proxy port are configuration, not constants
  (`app.preview.*`), because they differ between kind and GKE.

## What still exists only in v1

| Feature | Where it goes in v2 |
|---|---|
| AI chat streaming, chat events, usage | `intelligence-service` (next) |
| File writes from AI output | `workspace-service` via Kafka saga |
| Gateway routing | `api-gateway` |
| Config server / Eureka | `config-service`, `discovery-service` |
| Kubernetes manifests | new `k8s/` folder in this repo (currently the kind cluster runs v1's manifests) |
| CI/CD | `.github/workflows` |
