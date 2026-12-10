# Status, roadmap and decisions

Last updated: 2026-12-10 (running on GKE behind promptcraft.byaniket.site).

## Commit history (newest last)

| Commit | What it established |
|---|---|
| `10ee75f` | scaffolded all seven modules |
| `a898d8a` | `common-lib` with shared security, errors, enums |
| `5ecad17` | auto-configuration + `.imports` registration |
| `956eb44` | account user model, datasource, JWT config |
| `e08e595` | account auth services (signup/login), `JwtUserPrincipal` |
| `0a7f7e2` | account auth controller, JWT-based `/me` |
| `11d5bde` | account stateless security config |
| `b12f484` | lowercase `id` in profile/plan responses |
| `e3a141f` | billing: plans, subscriptions, Stripe, webhooks |
| `bb98c2d` | internal plan API for other services |
| `0238ba5` | workspace projects + `ProjectMember` model (userId, no User entity) |
| `27b4c29` | project limit enforcement via account call, JWT forwarding |
| `0b12002` | files: MinIO storage + starter template copy |
| `32e6564` | members and roles, account user lookup |
| `770e1f7` | preview deploy onto runner pods + Redis routes |
| `856c02a` | workspace internal project/tree/save endpoints |
| `f7a9352` | AI provider switched to OpenCode Go (`deepseek-v4.1-flash`) |
| `40bbb6f` | chat sessions and history |
| `f3fd2a4` | streaming chat over SSE |
| `8ae05d8` | `read_files` tool, event parsing, file writes via workspace |
| `a145565` | token usage tracking and daily 429 limits |
| `c1a24a1` | timeouts, retries, cancellation logging, first tests |
| (kafka infra) | KRaft broker in compose, Kafka starters/config, producer timeouts |
| (kafka contracts) | `FileStoreRequestEvent`, `FileStoreResponseEvent`, `ChatEventStatus`, shared topic beans |
| (kafka publisher) | FILE_EDIT events get `sagaId`/`status`; intelligence publishes instead of calling workspace |
| (kafka consumer) | workspace consumes requests, writes MinIO, dedupes via `processed_events`, replies |
| (kafka response) | intelligence consumes replies, PENDING → CONFIRMED/FAILED with the error message |
| (kafka tests) | duplicate request re-confirms without writing; second reply ignored; failed write not recorded |
| (saga verified) | live checks: duplicate replay, ignored second reply, MinIO failure → FAILED |
| `dc1ccfd` | config server trade-offs recorded |
| `44f48fc` | native config server + `config-repo/` |
| `2e0b98e` | services fetch their YAML from the config server |
| `b389d14` | Eureka registry; services register |
| `cb82995` | `lb://` service-to-service calls through the load balancer |
| `1621264` | `common-lib` usable from servlet and reactive stacks |
| `80319f2` | reactive gateway, edge auth, CORS, request ids |
| `bdddf5d` | SSE streaming through the gateway |
| `59e8e51` | gateway auth and request-id tests, no server needed |
| (docs) | README, architecture, conventions and runbook consolidated |
| `3ac124d` | kubernetes manifests, jib images, k8s config profile |
| `95f961e`..`b93a38c` | config/URL/load-balancer/probe fixes found on kind |
| (gke) | GKE cluster, registry, stateful services, app services, previews, ingress |
| (domain) | promptcraft.byaniket.site behind Cloudflare, origin certificate, worker entry |
| (netpol) | GKE network policies for app, stateful services and previews |

## Done

- [x] Module scaffolding (7 modules)
- [x] Shared library: JWT filter/util, error envelope, exceptions, enums, `PlanDto`, `UserDto`
- [x] account-service: signup/login/me, plans, subscriptions, Stripe checkout/portal/webhook,
      internal user + plan endpoints
- [x] workspace-service: project CRUD (soft delete), files in MinIO + starter template,
      members/roles with permission checks, plan-limited creation, preview deploy + Redis routes
- [x] Cross-service call pattern (RestClient + JWT forwarding + envelope unwrapping)
- [x] intelligence-service: chat sessions/history, SSE streaming, file tools, file writes,
      usage tracking and daily limits on OpenCode Go
- [x] Hardening: client timeouts, GET retries, stream cancellation logging, parser/mapper tests
- [x] File-write saga: PENDING event → workspace consumer (deduped by sagaId) → reply →
      CONFIRMED/FAILED; duplicate-delivery and failure branches covered by unit tests
- [x] Config server, Eureka discovery, load-balanced clients, reactive gateway with edge auth
- [x] Gateway tests that run without any infrastructure; docs consolidated for handover
- [x] GKE deployment: cluster, Artifact Registry, stateful services, app services, previews,
      ingress with a Cloudflare Origin certificate, and the Cloudflare Worker entry
- [x] GKE network policies (Calico) covering app, stateful and preview traffic
- [x] Frontend image built and served by nginx inside the cluster

## Next (in order)

1. ~~intelligence-service~~ — done. ~~File-write saga~~ — done.
2. **Kafka + SAGA** — done and verified live (duplicate replay re-confirms without rewriting,
   a second reply is ignored, a failed MinIO write ends FAILED with its reason). Follow-ups:
   a transactional outbox, and poison-message handling.
3. ~~api-gateway~~ — done: routes, edge JWT, CORS, request ids, SSE passthrough.
4. ~~config-service + discovery-service~~ — done: native config repo, Eureka registration,
   `lb://` clients. Remaining: k8s profile and the manifests phase.
5. ~~Frontend integration~~ — done: local and in-cluster; nginx serves the built app.
6. ~~k8s manifests for v2~~ — done on kind and GKE. The app runs at
   `https://promptcraft.byaniket.site`; previews use sslip.io.
7. **CI/CD** — GitHub Actions: build and test each service, publish images, deploy; a
   validation workflow for the config repository.
8. **Cost** — spot node pool, lower CPU requests, preview reaper; optional Cloudflare Tunnel
   to replace the GCP load balancer.
9. **Hardening** — outbox, poison messages, plan caching, fail-closed limits, preview
   readiness, undeploy, zip download, saga integration test.

## Decisions log

| Decision | Why |
|---|---|
| New repo, monorepo of services | clean v2 history; per-service CI path filters; matches how the course structured it |
| `RestClient` instead of Feign | avoids adding Spring Cloud to workspace; same job with no extra dependency |
| `ProjectMember` stores `userId`, no `User` entity | user records belong to account's database; cross-service JPA relations are impossible |
| Role stored as `@Enumerated(STRING)` | readable DB rows; safe because schema is new |
| Kept the `ApiResponse` envelope | the existing React frontend already unwraps `{data:...}` |
| Plan limits decided in account, enforced in workspace | account owns billing; workspace owns project counts |
| Limit check is **fail-open** when the plan is null | preferring availability; revisit if billing correctness matters more |
| Route TTL of 6 hours | stale preview routes disappear if a pod dies |
| Deploy waits for Vite to answer before returning | prevents the proxy serving 502 on first load |
| `setsid nohup` for the dev server | it must survive the `kubectl exec` session closing |
| `RestClient.builder()` static factory | Boot 4 does not auto-configure `RestClient.Builder` without an extra starter |
| OpenCode Go endpoint `.../inference/go/openai` | pay-as-you-go endpoint rejects Go keys with "insufficient balance" |
| Send `x-opencode-session` on AI calls | Go rejects requests without it (rest/webclient customizers add it) |
| Default model `deepseek-v4.1-flash` | strong code/tool use at low allowance cost; override with `AI_MODEL` |
| Token passed explicitly to tools and finalizer | tool calls and background saves run off the request thread, where the request context is empty |
| Kafka in KRaft mode, host listener `29092` | single broker, no ZooKeeper; 29092 keeps host clients off the container-internal 9092 |
| Producer timeouts 5s/10s instead of 120s default | a stopped broker should fail the event quickly, not leave it silently pending |
| Topics declared in `common-lib` as `NewTopic` beans | both services get the same names and partitions; the `@ConditionalOnClass` guard keeps account and gateway out |
| `KafkaAdmin` lives in `org.springframework.kafka.core` on Spring Kafka 4 | the package moved from `.kafka.config`; a name based condition skipped the config silently |
| `ChatEvent.sagaId` + `status` + `statusMessage` | only FILE_EDIT rows are part of a saga; other event types leave them null |
| Publish key is `projectId` | one project maps to one partition, so two edits to the same file keep their order |
| `KafkaTemplate.send` wrapped in try/catch | it throws on the caller thread when metadata is unavailable, so `whenComplete` alone loses the failure |
| `processed_events` keyed by sagaId | Kafka gives at-least-once; a replayed request must re-answer without writing the file twice |
| Config served by a config server, not Postgres | datasource credentials are themselves config; deploy-time values do not belong with runtime data |
| Config server is replaceable by k8s ConfigMaps/Secrets | a learning/standardisation choice at this size, not a hard requirement |
| Consumers fetch config at startup | applying a change means a restart, or `/actuator/refresh` for `@RefreshScope` values |
| Preview host is `project-<id>.localhost:8090` locally | there is no wildcard DNS in dev; browsers resolve `*.localhost` to this machine |
| A deploy fails if the route or dev server is missing | a URL that opens to a 502 is worse than an error |
| The model may not rewrite build tooling | a rewritten `package.json` once dropped `@vitejs/plugin-react` and broke Vite |
| Failures answered, not thrown | a failed write is a business result the producer must see, not a reason to replay forever |
| Failed reply allowed to throw | offset stays uncommitted; the replay hits the duplicate branch and answers again |
| Only the first reply counts | replies can repeat; an event that already left PENDING ignores later ones |
| Pin both `okhttp` and `okhttp-jvm` 5.1.0 | MinIO 8.6.0 needs OkHttp 5, whose JVM classes are a separate artifact |
| JWT forwarding via `RequestContextHolder` | the raw token is not stored in the security context; the header is |

## Known gaps / TODOs

- **No fail-closed option** for the plan lookup; account downtime lets project creation through.
- **No caching** of the plan; every create makes one HTTP call.
- **No transactional outbox**: a crash between saving the PENDING row and publishing leaves it
  PENDING forever. A reconciliation job or an outbox table is the fix.
- **No poison-message handling**: a record that cannot be deserialized (for example one produced
  without the JsonSerializer type header) is retried indefinitely and blocks its partition.
  A bounded error handler plus a dead-letter topic is the fix.
- **Preview readiness only checks HTTP 200**: Vite can answer 200 while a CSS or JS transform
  fails (for example a missing dependency), so the browser still shows an error overlay even
  though the deploy succeeded. Fetching the entry modules during the check would catch it.
- **JWT forwarding only works on request threads**; the saga consumer runs inside workspace and
  calls the storage service directly, so it needs no token.
- **No `Preview` entity/repository**; deploy state lives in pod labels + Redis only.
- **No undeploy endpoint**; routes expire via TTL instead of explicit deletion.
- **Config server is a boot-time dependency**; with `optional:configserver` a missing server
  leaves the service without a datasource, so the failure is late and indirect.
- **Eureka is local-dev only**; Kubernetes Service DNS will replace it, so DiscoveryClient
  code should stay limited to the `lb://` URLs.
- **Cloudflare's 100-second proxy limit** cuts a synchronous preview deploy on a cold pod:
  the client sees 524 while the workspace finishes and registers the route. An async deploy
  with a status endpoint is the fix.
- **Node pool is one on-demand node**; spot instances and lower requests are not applied yet.
- **Previews use sslip.io**; a wildcard subdomain needs a paid or ACME certificate.
- **Network policies allow probes from `10.128.0.0/20`** (the node subnet); update if the
  cluster subnet changes.

## How to resume after a context reset

1. Read `docs/README.md` and this file.
2. `git log --oneline | head -20` to see where the code is.
3. `docker start pgvector-db-promptcraft minio-promptcraft` if infra is down.
4. Start config (8888), discovery (8761), the three services, then the gateway (8080)
   per `local-dev.md`.
5. Run one smoke test from `local-dev.md` to confirm the environment.
6. Pick the first unchecked item under **Next** and continue with the same rhythm:
   one layer at a time → compile → run → curl → atomic commit → update this file.
