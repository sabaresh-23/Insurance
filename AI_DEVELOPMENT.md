# AI-assisted development guidance

This file records repository-specific guidance for AI coding assistants and contributors. Treat the source code, tests, and Flyway migrations as authoritative when documentation differs.

## Project conventions

- Use Java 21, Spring Boot 3.4.x, Maven, MySQL, and the existing modular monolith package layout under `com.sabaresh.insurance`.
- Keep controllers focused on HTTP binding, validation, authorization, and response codes. Put business rules and transactional changes in services and domain objects.
- Keep each capability's API, service, repository, DTOs, and tests within its existing module. Route cross-module integrations through service-level boundaries rather than embedding domain rules in controllers.
- Use `BigDecimal` for money and preserve the existing currency precision and rounding conventions.
- Persist schema changes as a new sequential Flyway migration. Do not edit migrations that may already have been applied.
- Preserve historical policy versions and append-only claim, policy, underwriting, and endorsement transaction history.
- Follow the existing role and ownership authorization helpers; do not rely on controller visibility as the only access check.
- Treat customer, policy, claim, document, and authentication data as sensitive. Do not log request payloads, secrets, or uploaded content.
- XML inputs must keep DTD/external entity processing disabled and be validated against a narrowly defined request shape.

## Validation workflow

Run the narrow relevant test first, then the full verification:

```powershell
mvn -Dtest=TargetTest test
mvn verify
git diff --check
```

`DatabaseMigrationIntegrationTest` uses Testcontainers and MySQL 8.4. It skips when Docker is unavailable, but should run in CI where Docker is available. Do not report a live MySQL migration as verified unless that integration test actually ran.

The GitHub Actions workflow runs Maven verification and builds the container image on pull requests and pushes to `main`.

## Database and deployment safety

- Keep database credentials and JWT signing keys in environment configuration, never in source control.
- The runtime container runs as a non-root user. Keep the document volume writable by UID 10001.
- Back up the MySQL data and document-storage volume together; document metadata alone cannot restore file bytes.
- New cloud document storage or partner integrations must implement the existing module boundary without bypassing authorization or business validation.
- Do not claim actuarial, legal, regulatory, or official ACORD compliance; the implementation is a demonstration system.

## Documentation

Update the README when API behavior, setup, environment variables, or simplified business assumptions change. Keep the Mermaid architecture and workflow diagrams in `docs/architecture-and-workflows.md` aligned with actual service behavior.
