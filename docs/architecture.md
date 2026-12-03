# Architecture

## Service map

```
                     browser / frontend (:5173)
                            │
                            ▼
                     api-gateway :8080
              JWT check · CORS · X-Request-Id
        /api/v1/account/**      → lb://account-service
        /api/v1/workspace/**    → lb://workspace-service
        /api/v1/intelligence/** → lb://intelligence-service
                            │
                 discovery-service :8761 (Eureka)
                 config-service :8888 (native config-repo/)
                            │
        ┌───────────────────┼────────────────────┐
        ▼                   ▼                    ▼
 account-service      workspace-service    intelligence-service
 :9050 /account       :9020 /workspace      :9030 /intelligence
        │                   │                    │
   promptcraft_        promptcraft_         promptcraft_
   account DB          workspace DB          intelligence DB
                            │                    │
                 MinIO (project files) · Redis (preview routes)
                            │
                    Kubernetes runner pods
                            │
                 Kafka: file-write saga
```

Services register with Eureka under `spring.application.name`; the gateway and the
services resolve each other through `lb://` URIs. All configuration is fetched from
the config server at startup.

## Startup order

1. `config-service` (8888) — serves `config-repo/`.
2. `discovery-service` (8761) — the registry.
3. `account-service`, `workspace-service`, `intelligence-service` — register themselves.
4. `api-gateway` (8080) — starts routing to the names above.

A running service keeps the configuration it fetched at startup, so restart it to
apply a change. The config server itself re-reads files per request.

## Services: responsibility and data

| Service | Port / context | Owns | Does not own |
|---|---|---|---|
| `account-service` | 9050 / `/account` | users, credentials, JWT issuing, plans, subscriptions, Stripe state | projects, files, chat |
| `workspace-service` | 9020 / `/workspace` | projects, project files (metadata + MinIO objects), membership/roles, preview deployments | user records, plans, billing |
| `intelligence-service` | 9030 / `/intelligence` | chat sessions/messages/events, AI streaming, token usage | project data (asks workspace), plans (asks account) |
| `common-lib` | — | JWT filter/util/principal, `ApiError`/`ApiResponse`, global handlers, enums, shared DTOs (`PlanDto`, `UserDto`) | any domain entity |

**Rule:** a service only reads and writes its own database. Cross-service data is fetched over HTTP
or, later, through events. There are no JPA relationships across service boundaries.

## Data stores

| Store | Used for | Notes |
|---|---|---|
| Postgres (container `pgvector-db-promptcraft`, port 9010) | `promptcraft_account`, `promptcraft_workspace`, `promptcraft_intelligence` | one database per service; no cross-database joins |
| MinIO (port 9000) | bucket `starter` (React/Vite template), bucket `projects` (`<projectId>/<path>`) | file bodies only; Postgres stores paths |
| Redis (port 6379) | key `route:<host>` → `<podIp>:5173`, TTL 6h | writer: workspace deploy; reader: proxy |
| Kafka (compose, port 29092) | `file-storage-request-event` (intelligence → workspace), `file-store-responses` (workspace → intelligence) | key is the project id, so a project's writes stay ordered |

## Configuration service: trade-offs

Configuration is served by a dedicated Spring Cloud Config server backed by the
native `config-repo/` directory. Services do not read configuration from Postgres.

| Option | Why it was not chosen |
|---|---|
| Config duplicated in each service's YAML | same values drift per service and environment, and a change means rebuilding every image |
| Services reading a config table from the database | the datasource credentials are themselves config (bootstrap problem); deploy-time data would share a home with runtime data |
| Kubernetes ConfigMaps/Secrets | valid at this size; the config server is kept as the non-Kubernetes, multi-service option and stays replaceable |

Consumers fetch their configuration **at startup**, so changing a value requires a
restart (or an explicit `/actuator/refresh` for `@RefreshScope` properties). The
server itself re-reads native files on every request and does not need restarting.


## Security model

- **Issue:** account-service signs JWTs with `jwt.secret-key` (HS384). Claims: `sub` (username),
  `userId`, `name`, `iat`, `exp`.
- **Validate:** `common-lib` registers `JwtAuthFilter` in every service. It parses the
  `Authorization: Bearer` header and puts a `JwtUserPrincipal` into the `SecurityContext`.
- **Current user:** `AuthUtil.getCurrentUserId()` reads it from the context. Services never trust
  a userId passed in the body.
- **Per-service config:** each service declares its own `SecurityFilterChain`
  (stateless, CSRF off, `JwtAuthFilter` before the username/password filter).
- **Cross-service calls:** workspace copies the incoming `Authorization` header onto account calls
  (`JwtForwardingInterceptor`), so account sees the same user. This works on request threads only;
  background consumers will need a different mechanism.

## Business rules that live in a specific service

| Rule | Where | Why |
|---|---|---|
| Password hashing, token issuance | account | identity is account's concern |
| Plan limits (`maxProjects`) | account decides, workspace enforces | account owns billing; workspace owns project counts |
| Project ownership/membership | workspace | rows live in `project_members` |
| Permission checks (`VIEW`/`EDIT`/`DELETE`/`MANAGE_MEMBERS`) | workspace (`SecurityExpressions`) | roles are workspace data |
| Starter template copy | workspace | files belong to workspace/MinIO |
| Preview lifecycle | workspace | it owns the k8s runner pool integration |

## Request flows

Every external call enters at `:8080`; the gateway strips `/api/v1` before forwarding,
so `/api/v1/workspace/projects` reaches workspace as `/workspace/projects`.

### Auth
```
POST /api/v1/account/auth/signup  → gateway → account /auth/signup
  account: validate, hash password, save user, sign JWT → {token, user}
```

### Create project (with plan limit)
```
POST /api/v1/workspace/projects
  workspace: JWT → userId
             → GET account /internal/v1/billing/current-plan   (JWT forwarded)
             ← PlanDto{ name, maxProjects, ... }
             count owned projects in project_members (deleted excluded)
             if owned >= maxProjects → 400
             else save project, insert OWNER member, copy starter files from MinIO
```

### Read a file
```
GET /api/v1/workspace/projects/{id}/files          → tree from project_files
GET /api/v1/workspace/projects/{id}/files/content?path=index.html
  workspace: @PreAuthorize("security.canViewProject(#projectId)")
             MinIO getObject projects/{id}/index.html
```

### Write a file (saga)
```
chat stream ends
  intelligence: save FILE_EDIT event (status PENDING, new sagaId)
                publish FileStoreRequestEvent, key = projectId
                  → file-storage-request-event
  workspace:    consume → write MinIO → record sagaId in processed_events
                → publish FileStoreResponseEvent, key = projectId
  intelligence: PENDING → CONFIRMED | FAILED from the response
```
The chat path no longer calls `PUT /workspace/internal/v1/projects/{id}/files`; that
endpoint remains for manual testing. A redelivered request is answered again but not
written again, because `processed_events` already holds its sagaId.

### Invite a member
```
POST /api/v1/workspace/projects/{id}/members  {username, role}
  workspace: @PreAuthorize("security.canManageMembers(#projectId)")
             → GET account /internal/v1/users/by-username?username=...  (JWT forwarded)
             save project_members row (projectId, userId, role)
```

### Deploy a preview
```
POST /api/v1/workspace/projects/{id}/deploy
  workspace: claim idle runner pod  (label status=idle → busy, project-id=<id>)
             exec syncer: mc mirror projects/<id>/ → /app
             exec runner: npm install
             exec runner: setsid npm run dev --host 0.0.0.0 --port 5173
             wait until :5173 answers
             Redis SET route:project-<id>.<preview-domain> = <podIp>:5173 (TTL 6h)
             return http://project-<id>.<preview-domain>:<proxy-port>

Browser: GET http://project-<id>.<preview-domain>:<proxy-port>/
  proxy: Host header → Redis lookup → forward to pod:5173
```

## Shared library contract

`common-lib` contributes beans through
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`:

```
com.promptcraft.common.config.SharedSecurityAutoConfiguration
com.promptcraft.common.config.SharedExceptionAutoConfiguration
```

- `SharedSecurityAutoConfiguration` → `AuthUtil`, `JwtAuthFilter`
- `SharedExceptionAutoConfiguration` → imports `GlobalExceptionHandler`, `GlobalResponseHandler`

Because services scan only their own package (`com.promptcraft.<service>`), library classes are
invisible without that file. Adding new shared beans means adding them to an auto-configuration.

## Response envelope

Every controller response is wrapped by `GlobalResponseHandler`:

```json
{ "data": { ... }, "timeStamp": "..." }
```

Errors become:

```json
{ "error": { "status": "400 BAD_REQUEST", "message": "...", "timestamp": "..." } }
```

`String`/`byte[]` responses and `null` bodies are intentionally **not** wrapped.
