# Frontend API Integration, Type Safety, Errors & Security

## 1. OpenAPI Codegen & Strict TypeScript
- When approved backend OpenAPI YAML (`docs/architecture/openapi/`) changes, regenerate types via `.\mvnw.cmd -pl frontend validate -Popenapi` (or `npm --prefix frontend run generate:openapi`), never hand-edit `src/api/generated/`, and inspect the git diff.
- Avoid `any`, `@ts-ignore`, and unvalidated type assertions (`as Foo`). Parse DOM/select string values with explicit runtime allowlists.
- Any unavoidable escape hatch MUST include `// shortcut: <reason>, <limit>`.
- Keep monetary input values as strings until validated and submitted to backend; never perform currency arithmetic in JS `Number` floats.

## 2. Canonical Error Mapping (RFC 7807)
- Parse `application/problem+json` centrally in `src/api/client.ts`.
- Normalize ALL caught errors with `toProblemDetail(...)`, `createNetworkProblem(...)`, and `createClientValidationProblem(...)` from `src/lib/problemDetailMapper.ts`.
- **Correct:** `catch (err) { setError(toProblemDetail(err, 'Save Failed', 'Could not reach server.', '/api/v1/...')); }`
- **Wrong:** `catch (err) { if (err instanceof ApiProblemError) setError(err.problem); }` (silently drops network/timeout errors).
- Render `<ErrorBanner>` showing `errorCode` and `traceId`; never leak internal backend class names into user-facing copy.

## 3. UI States, Accessibility & Security
- Every async view MUST explicitly handle `loading`, `error`, `empty`, and `success` states.
- Prefer native HTML semantics (`<button>`, `<label htmlFor>`, `role="dialog"`, `aria-modal="true"`) and reuse `components/ui/Modal` & `StatusBadge`.
- Never use `dangerouslySetInnerHTML` with untrusted content; never store access tokens or secrets in `localStorage`/`sessionStorage`; never commit API keys in `.env`.
