# Backend Package Layout & Acyclic Layering

## 1. Standard Package Layout
Under `project.base_package` (`project-profile.yaml`), organize by **vertical business module**:
```text
<base_package>/
├── common/             # Pure technical infrastructure ONLY (zero domain rules or business-module imports)
│   ├── api/            # GlobalExceptionHandler (RFC 7807), ProblemDetailFactory, DomainErrorCategory, ErrorCode, PageResponse
│   ├── security/       # SecurityConfig, SecurityProblemWriter, CurrentUserProvider, JwtAuthenticationFilter, PublicEndpoints
│   ├── observability/  # MaskingUtils (PII + secret redaction), TraceCorrelationFilter (W3C traceparent)
│   └── config/         # ClockConfig (UTC), JacksonConfig
├── <small-module>/     # Flat 1-package module (e.g., audit/, limit/) when <= ~8 classes: public contracts + package-private internals
└── <feature>/          # Larger vertical domain (e.g., auth/, referencedata/, fxdeal/):
    ├── api/            # @RestController, @Valid Request DTO records, HTTP-edge helpers (cookie/request sanitizers)
    ├── application/    # @Service (@Transactional boundaries, AuthZ checks), query/command/guard helpers, immutable Response DTO records
    ├── domain/         # Entities, Value Objects, Domain Ports, Domain Exceptions (DomainErrorCategory), ErrorCode enum, Domain Rules
    └── infrastructure/ # Spring Data JPA Repositories, External/Security Adapters, @ConfigurationProperties implementing domain ports
```

## 2. Flat vs. 4-Layer & Visibility Rules
- Use a **flat single package** for small cohesive modules (`≤ ~8` classes) with `package-private` internals.
- Adopt **4 sub-packages** (`api/`, `application/`, `domain/`, `infrastructure/`) when a module has multi-endpoint controllers, domain rules, and multiple repositories.
- Prefer `package-private` for internal adapters/helpers. Never move module-owned concepts into `common/` without an approved ADR.

## 3. Correct vs. Wrong Code Organization Examples
- **Ports & Infrastructure Inversion**
  - **Correct:** Declare domain ports (e.g., token provider, config settings) in `<feature>/domain/`; have `<feature>/infrastructure/` classes implement them.
  - **Wrong:** Declare a port in `<feature>/application/` and implement it in `<feature>/infrastructure/` (creates an `application <-> infrastructure` cycle).
- **Domain Exceptions**
  - **Correct:** Throw `DomainException` with HTTP-free `DomainErrorCategory` + module `ErrorCode` inside `<feature>/domain/`.
  - **Wrong:** Importing `org.springframework.http.HttpStatus` inside `<feature>/domain/`.
- **HTTP Helpers & Service Decomposition**
  - **Correct:** Keep servlet/cookie sanitizers in `<feature>/api/` depending on domain config ports; split large services into focused query, command, guard, and audit helpers.
  - **Wrong:** Placing servlet helpers in `<feature>/infrastructure/` and importing them from `<feature>/api/`, or accumulating 800+ lines in one God service.
