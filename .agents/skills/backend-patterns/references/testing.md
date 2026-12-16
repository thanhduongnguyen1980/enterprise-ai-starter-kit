# Backend Testing, Isolation & Do/Don't Reference

## 1. Test Pyramid & Automated Guards
- **Architecture & Contract Guards:** `ArchitectureBoundaryTest` (module/layer import DAG) and `RepositoryJpqlContractTest` (zero hardcoded JPQL enum FQCNs) execute on every backend test run.
- **Unit (`*Test.java`):** JUnit 5 + Mockito + AssertJ (no Spring context, fast).
- **Web Slice (`*ControllerTest.java`):** `@WebMvcTest` verifying `@Valid`, RFC 7807 JSON shape, `401/403` AuthZ, and HTTP status codes.
- **Persistence (`*RepositoryTest.java`):** `@DataJpaTest` (ask before starting Docker/Testcontainers per `.agents/local-env.md`).
- **Cross-Module Test Isolation:** Use shared stubs in `common.security` (e.g., `StubJwtTokenVerifier`) so module slice tests never import another business module's `infrastructure/` internals.
- **Synthetic Data Only:** Zero real PII, tokens, or production dumps in fixtures.

## 2. Do / Don't Quick Reference
| Avoid (Don't) | Do Instead |
|---|---|
| Returning JPA `@Entity` from `@RestController` | Map to dedicated immutable `record` Response DTO in `application/` |
| Hardcoding enum FQCNs in `@Query` | Bind enum via `@Param("status")` with a `default` repo convenience method |
| `repository.save(entity)` then reading `@Version` | Call `repository.saveAndFlush(entity)` so `@Version` increments before mapping |
| `repository.findById(id)` without owner/desk check | Scope query or verify ownership in `application/` service (Anti-IDOR) |
| Calling remote HTTP/MQ inside `@Transactional` | Prepare state -> commit -> remote call (or outbox) -> update status |
| `new BigDecimal(0.1)` or `double amount` | `new BigDecimal("0.10")` / `BigDecimal.valueOf(...)` + explicit `RoundingMode` |
| Modifying an applied `V1`/`V2` SQL file | Add a new versioned `V{n}__<desc>.sql` Flyway migration |
