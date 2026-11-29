# Conventions — how this codebase is organised

Follow these when adding anything. They exist so a fresh agent (or human) can predict where code
lives without searching.

## 1. Module layout

One Spring Boot app per service folder:

```
<service>/
  pom.xml
  src/main/java/com/promptcraft/<service>/
    <Service>Application.java        @SpringBootApplication, at the package root
    config/                          Spring @Configuration beans (security, clients, storage)
    controller/                      REST controllers only, no business logic
    dto/                             request/response records, grouped by feature
    entity/                          JPA entities for THIS service's database only
    repository/                      Spring Data repositories
    mapper/                          MapStruct interfaces
    service/                         interfaces
    service/impl/                    implementations
    client/                          HTTP clients to other services
    security/                        service-specific security expressions (workspace only)
  src/main/resources/application.yaml
```

Package root is `com.promptcraft.<short-name>`: `account`, `workspace`, `intelligence`,
`gateway`, `config`, `discovery`, `common` (library).

## 2. Paths — the three-layer rule

| Layer | Owns | Written where |
|---|---|---|
| Gateway | `/api/v1` prefix | gateway route config |
| Servlet | context path (`/account`, `/workspace`) | `application.yaml` |
| Controller | resource path (`/auth`, `/projects`) | `@RequestMapping` |

Never write `/api/v1` or the context path in a controller. A controller for
`/api/v1/workspace/projects` is `@RequestMapping("/projects")` in workspace-service.

## 3. Dependency wiring

Each service's `pom.xml` must contain:

```xml
<dependency>
  <groupId>com.promptcraft</groupId>
  <artifactId>common-lib</artifactId>
  <version>0.0.1-SNAPSHOT</version>
</dependency>
```

and, in **both** `default-compile` and `default-testCompile` executions of
`maven-compiler-plugin`, these annotation processors:

```xml
<path><groupId>org.projectlombok</groupId><artifactId>lombok</artifactId></path>
<path><groupId>org.mapstruct</groupId><artifactId>mapstruct-processor</artifactId><version>1.6.3</version></path>
<path><groupId>org.projectlombok</groupId><artifactId>lombok-mapstruct-binding</artifactId><version>0.2.0</version></path>
```

After changing `common-lib`, run `./mvnw install` **in common-lib** before compiling a service.

## 4. Adding a new endpoint — checklist

1. DTO record under `dto/<feature>/`.
2. Service interface method + implementation (business logic here, not in the controller).
3. Controller method returning `ResponseEntity<...>` with `@Valid` on request bodies.
4. Authorization: `@PreAuthorize("@security.canViewProject(#projectId)")` etc. on project-scoped
   endpoints, or `anyRequest().authenticated()` as the default.
5. If the endpoint returns data from another service, add a method on the relevant `*Client`.
6. Compile, run, curl it (both success and failure case), then commit.
7. Update `docs/status.md`.

## 5. Error handling

Use the shared exceptions from `com.promptcraft.common.error.exceptions`:

- `BadRequestException` → 400
- `ResourceNotFoundException` → 404
- Anything else → 500 via `GlobalExceptionHandler`

Never throw `RuntimeException` for user-facing validation; it produces a 500.

## 6. Entities and cross-service data

- An entity may only reference tables in the same database.
- **Never** add `@ManyToOne User` in another service. Store `userId` as a scalar
  (see `ProjectMember` / `ProjectMemberId`).
- If a response needs a username, call account-service and enrich the DTO
  (`ProjectMemberServiceImpl.toMemberResponse` is the example).

## 7. Calling another service

- Use `RestClient` with a bean per target service (`RestClientConfig`).
- Always add `JwtForwardingInterceptor` so the caller's token travels along.
- Responses arrive wrapped; unwrap `ApiResponse<T>` with `ParameterizedTypeReference`.
- Handle 404 explicitly (`HttpClientErrorException.NotFound`) instead of letting it become a 500.
- Base URL comes from config (`services.account.url`), never a hardcoded literal in code.

## 8. Configuration

- Per-service `application.yaml` holds only what is local/dev right now (config-server comes later).
- Secrets come from the repo-root `.env`:
  ```yaml
  spring:
    config:
      import: optional:file:../.env[.properties]
  ```
- Local infrastructure values use env vars with dev defaults, e.g.
  `url: ${MINIO_URL:http://localhost:9000}`.

## 9. Commits

Atomic and human:

- one logical change per commit
- 1 subject line + 2-3 lines of body explaining the *why*
- never commit `.env`, keys, or generated build output
- verify compile (and where possible runtime) before committing
