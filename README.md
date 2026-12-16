# Insurance Policy Management System

A Java 21 and Spring Boot modular monolith for insurance policy administration. This repository is being built in phased increments; the current implementation includes the Phase 2 foundation, Phase 3 authentication/customer management, Phase 4 product/coverage management, Phase 5 quotes/premium estimates, Phase 6 rule-based underwriting, Phase 7 policy issuance and lifecycle, Phase 8 endorsements and policy versioning, Phase 9 renewal and cancellation, Phase 10 claims management, and Phase 11 document management and XML integration.

## Architecture

The application is a single deployable Spring Boot service organized by business capability. Each module is intended to own its API, application services, domain rules, and persistence. Modules communicate through in-process application/domain interfaces; external insurance systems are isolated behind integration adapters.

```mermaid
flowchart TB
    Client[REST clients] --> App[Spring Boot application]
    App --> Customer[Customer]
    App --> Product[Product and coverage]
    App --> Quote[Quote and pricing]
    App --> Underwriting[Underwriting]
    App --> Policy[Policy lifecycle]
    App --> Claims[Claims]
    App --> Documents[Document management]
    App --> Integration[External integration adapters]
    Customer --> DB[(MySQL)]
    Product --> DB
    Quote --> DB
    Underwriting --> DB
    Policy --> DB
    Claims --> DB
    Documents --> DB
    Documents --> Storage[Local / replaceable storage adapter]
```

## Current progress

- [x] Phase 1 — Requirements, architecture, workflows, and initial data model
- [x] Phase 2 — Spring Boot setup, initial Flyway migration, MySQL Compose setup, and health endpoints
- [x] Phase 3 — JWT authentication, role authorization, customer profiles, search, and addresses
- [x] Phase 4 — Effective-dated products, coverages, product configuration, and lifecycle
- [x] Phase 5 — Quote workflow, product/risk snapshots, and configurable premium calculation
- [x] Phase 6 — Rule-based eligibility, quote assessment, manual review, and decision history
- [x] Phase 7 — Quote conversion, policy issuance, coverage-term lifecycle, and transaction history
- [x] Phase 8 — Endorsements and policy versioning
- [x] Phase 9 — Renewal and cancellation
- [x] Phase 10 — Claims management
- [x] Phase 11 — XML integration and document management
- [x] Phase 12 — Full testing, CI, deployment, and documentation

## Prerequisites

- Java 21
- Maven 3.9+
- Docker with Docker Compose v2 (for the containerized setup)

## Run locally

Start MySQL and the application:

```powershell
Copy-Item .env.example .env
docker compose up --build
```

Flyway applies versioned schema migrations at application startup. The API listens on `http://localhost:8080`; health endpoints are available at `/actuator/health` and `/actuator/health/readiness`.

The sample `.env` contains a development-only JWT signing key. Replace it with a randomly generated Base64-encoded key of at least 32 bytes before use outside local development. Customer signup is public; subsequent customer profile and address access is restricted to that customer or authorized staff. Staff search is limited to ADMIN, POLICY_AGENT, and UNDERWRITER roles.

To provision the first administrator, set both `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` in `.env` before startup. The password must be at least 12 characters and no more than 72 UTF-8 bytes. The account is created only if its email is not already registered; startup does not reset existing credentials. This demonstration does not include staff-account provisioning; provision other roles through a separately controlled process.

To run the application directly, start a MySQL 8.4 database, then set the connection variables and run Maven:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/insurance"
$env:DB_USERNAME = "insurance"
$env:DB_PASSWORD = "insurance"
$env:JWT_SECRET_BASE64 = "replace-with-a-random-base64-secret-of-at-least-32-bytes"
mvn spring-boot:run
```

The database schema is managed by Flyway. Hibernate is configured with `ddl-auto: validate` so it checks the migrated schema instead of changing it. Never use the example credentials outside local development.

### API reference

Swagger UI is available at `http://localhost:8080/swagger-ui/index.html`, and the OpenAPI specification is at `http://localhost:8080/v3/api-docs`. The reference documents bearer-token security for protected operations. Set `OPENAPI_ENABLED=false` to disable both endpoints in an environment where interactive API documentation should not be exposed.

## Authentication and customer APIs

`POST /api/v1/customers` registers a customer and CUSTOMER login account. `POST /api/v1/auth/login` accepts email and password and returns a short-lived HS256 bearer token. Send it as `Authorization: Bearer <accessToken>` to protected endpoints.

- `GET /api/v1/customers/{id}` — the customer, ADMIN, POLICY_AGENT, or UNDERWRITER may read a profile.
- `PUT /api/v1/customers/{id}` — the customer, ADMIN, or POLICY_AGENT may update a profile.
- `GET /api/v1/customers?query=...` — ADMIN, POLICY_AGENT, or UNDERWRITER can search, with page size capped at 100.
- `/api/v1/customers/{id}/addresses` — the customer, ADMIN, or POLICY_AGENT can list, add, update, and remove addresses.

The JWT signing key is shared by the issuer and verifier; protect and rotate it appropriately. Roles are embedded in tokens, so role changes take effect after current tokens expire (15 minutes by default). Customers can retrieve their policy history through the policy search API.

## Product and coverage APIs

- `GET /api/v1/products?effectiveOn=YYYY-MM-DD&page=0&size=20` — authenticated users can list active products available on the requested date (defaults to today, UTC).
- `GET /api/v1/products/{productCode}` — retrieve a product, including its configuration and selected coverages.
- `POST /api/v1/products` and `PUT /api/v1/products/{productCode}` — ADMIN or POLICY_AGENT can create products in DRAFT and revise only DRAFT products.
- `POST /api/v1/products/{productCode}/activate` and `/deactivate` — ADMIN or POLICY_AGENT manage availability. Activation requires at least one selected coverage; deactivation retains the record.
- `GET /api/v1/coverages` and `GET /api/v1/coverages/{coverageCode}` — retrieve configured coverages.
- `POST /api/v1/coverages` — ADMIN or POLICY_AGENT can define coverage records.

Products use `AUTO`, `HOME`, or `PERSONAL` types. Product codes and coverage codes are normalized to uppercase. Effective end dates are inclusive. Product eligibility and premium configuration are JSON objects stored for the quote/underwriting phases; eligibility rules are not executed yet. Once a product is activated, its configuration cannot be overwritten; create a new product code for changed terms. Coverage definitions are immutable and are not deleted so existing product relationships remain intact.

Example `POST /api/v1/products` body:

Create a coverage first and replace `coverageId` below with the ID returned by `POST /api/v1/coverages`.

```json
{
  "productCode": "AUTO-PLUS",
  "productName": "Automobile Protection",
  "productType": "AUTO",
  "coverageDetails": {
    "summary": "Demonstration coverage package"
  },
  "eligibilityRules": {
    "minimumDriverAge": 18
  },
  "premiumConfiguration": {
    "basePremium": 120.00,
    "currency": "USD",
    "riskFactorRates": {
      "claimsLastFiveYears": 0.10
    },
    "additionalCharges": {
      "policyFee": 25.00
    },
    "discountRate": 0.05
  },
  "effectiveFrom": "2026-01-01",
  "effectiveTo": null,
  "coverages": [
    {
      "coverageId": 1,
      "required": true,
      "baseRate": 0.080000
    }
  ]
}
```

Eligibility JSON is evaluated during underwriting; the supported rule format is documented in the underwriting section. Premium configuration follows the calculation convention below.

## Quote and premium APIs

- `POST /api/v1/quotes` — create a quote for a customer and active product.
- `GET /api/v1/quotes/{quoteId}` — retrieve the quote, its premium breakdown, and the product/risk/coverage snapshots used for pricing.

Customers may quote only for themselves; ADMIN and POLICY_AGENT may quote for any customer. The owning customer, ADMIN, POLICY_AGENT, or UNDERWRITER may retrieve a quote. New quotes enter `PENDING_UNDERWRITING`; the quote is an estimate, not coverage or an underwriting approval. Quotes expire after 30 days and are marked `EXPIRED` when retrieved after expiry.

Premium configuration uses `basePremium` as an annual amount, `currency` as an ISO currency code, optional `riskFactorRates` as coefficients keyed by numeric risk-information fields, optional `additionalCharges` as named non-negative annual amounts, and optional `discountRate` from 0 to 1. Each selected coverage contributes `limit * baseRate` annually. Risk loading is `basePremium * sum(risk value * configured coefficient)`. The discount applies to annual base, coverage, risk, and additional-charge amounts. Components are prorated for the inclusive quote term using a simplified 365-day year, rounded to currency cents using HALF_UP, and summed with the discount subtracted. Quote terms are limited to 366 days. Taxes, jurisdictional rules, and actuarial pricing are not modeled.

Example `POST /api/v1/quotes` body:

```json
{
  "customerId": 7,
  "productCode": "AUTO-PLUS",
  "effectiveFrom": "2027-01-01",
  "effectiveTo": "2027-12-31",
  "riskInformation": {
    "claimsLastFiveYears": 1
  },
  "coverages": [
    {
      "coverageId": 1,
      "limit": 50000.00
    }
  ]
}
```

The quote stores snapshots of product configuration, submitted risk information, and selected coverages so later configuration changes do not rewrite the estimate's inputs. A quote is not approved or bound until it completes underwriting.

## Underwriting APIs

- `POST /api/v1/quotes/{quoteId}/underwriting/assess` — assess a pending, unexpired quote once using the eligibility rules captured in its product snapshot.
- `GET /api/v1/underwriting/cases?status=PENDING_REVIEW&page=0&size=20` — list cases by status; the default is the manual-review queue.
- `GET /api/v1/underwriting/cases/{caseId}` — retrieve the assessment and append-only decision history.
- `POST /api/v1/underwriting/cases/{caseId}/approve` and `/decline` — record an underwriter decision with a reason of 10–2000 characters.

ADMIN, POLICY_AGENT, and UNDERWRITER may assess quotes and view cases. Only ADMIN and UNDERWRITER may make manual decisions. Eligible quotes are approved automatically, hard eligibility failures are declined, and configured referral criteria or missing required risk details send a quote to manual review. Manual decisions apply only to cases in `PENDING_REVIEW`; each decision is retained as a separate history record, and quote/case writes are serialized to prevent concurrent conflicting decisions.

Eligibility rules are read from the immutable product snapshot. Supported optional fields are `minimumDriverAge`, `maximumDriverAge`, `maximumClaimsLastFiveYears`, and `maximumInsuredValue`. If a rule requires a risk field that is missing, the case is referred rather than treating missing data as zero. `riskScoreWeights` is an object mapping numeric risk-information fields to non-negative weights; `manualReviewScore` is an optional score threshold. A `manualReview` object may define `claimsLastFiveYearsAtLeast` and/or `insuredValueAbove`. `requiredQuestions` is an array of question keys; answers are supplied as values under `riskInformation.questions` when creating the quote. Missing answers are reported in the assessment and routed to manual review. The current workflow has no separate customer answer-submission endpoint.

Example product eligibility configuration:

```json
{
  "minimumDriverAge": 18,
  "maximumDriverAge": 85,
  "maximumClaimsLastFiveYears": 3,
  "maximumInsuredValue": 150000,
  "riskScoreWeights": {
    "claimsLastFiveYears": 10
  },
  "manualReviewScore": 25,
  "manualReview": {
    "claimsLastFiveYearsAtLeast": 2
  },
  "requiredQuestions": ["priorFraud"]
}
```

In the corresponding quote request, submit `riskInformation` such as `{"driverAge": 35, "claimsLastFiveYears": 1, "insuredValue": 50000, "questions": {"priorFraud": false}}`. This is a demonstration rules engine, not actuarial or jurisdiction-specific underwriting guidance.

## Policy issuance and lifecycle APIs

- `POST /api/v1/policies` with `{"quoteId": 123}` — issue a policy from a current, approved quote.
- `GET /api/v1/policies/{policyNumber}` — retrieve policy details, premium components, coverage selections, and the original product snapshot.
- `GET /api/v1/policies?customerId=7&status=ACTIVE&page=0&size=20` — search policies with optional customer and status filters.
- `GET /api/v1/policies/{policyNumber}/transactions` — retrieve the append-only issue/activation/expiration history.

Customers may issue only their own approved quotes and search only their own policies. ADMIN and POLICY_AGENT can issue policies; ADMIN, POLICY_AGENT, UNDERWRITER, and CLAIMS_ADJUSTER can search and read policies. Issuing converts the quote and creates the policy and its initial transaction in one database transaction. A policy whose term starts in the future enters `BOUND`; one whose term has started enters `ACTIVE`. A scheduled lifecycle worker runs every 60 seconds by default, activates bound policies on their effective start date, and marks them `EXPIRED` after the inclusive effective end date. Adjust the scan interval with `POLICY_LIFECYCLE_SCAN_DELAY` in milliseconds.

Policy numbers are generated identifiers with a database uniqueness constraint. The policy keeps the quote's product, selected-coverage, effective-date, and premium snapshots, so subsequent catalog changes do not rewrite issued terms. The schema includes the complete policy status vocabulary; see the following sections for renewal and cancellation behavior.

## Endorsements and policy versions

- `POST /api/v1/policies/{policyNumber}/endorsements` — create an endorsement.
- `GET /api/v1/policies/{policyNumber}/endorsements` — list a policy's endorsements.
- `GET /api/v1/policies/{policyNumber}/endorsements/{endorsementNumber}` — retrieve an endorsement.
- `GET /api/v1/policies/{policyNumber}/versions` — retrieve the append-only policy snapshots in version order.

The policy owner, ADMIN, or POLICY_AGENT can create endorsements; the policy owner and policy readers can view endorsements and versions. An endorsement may update customer details, replace the complete coverage selection, or replace the complete insured-item list. Omitted fields are unchanged. Required product coverages cannot be removed, and item IDs must be unique within the replacement list. Customer-detail edits affect the policy snapshot only; they do not update the customer's account profile.

Endorsement effective dates must be today or later, within the policy term, and submitted in chronological order; only one endorsement may use a given effective date. A same-day endorsement applies immediately. A future-dated endorsement creates a scheduled version without changing the current policy record; the lifecycle scheduler applies it on or after its effective date and appends a transaction.

Premium changes use the configured premium engine to price existing and revised terms over the remaining inclusive term, then add the difference to the previous cumulative premium components. When insured items are supplied, their insured values are summed into the version's `riskInformation.insuredValue` for any configured risk-factor pricing. The item list itself has no independent pricing formula, and endorsement changes do not rerun underwriting; taxes, payment collection/refunds, and jurisdictional rules are not modeled. Historical snapshots are retained in `policy_version`, and endorsement records and policy transactions are not overwritten.

## Renewal and cancellation

Renewal endpoints:

- `POST /api/v1/policies/{policyNumber}/renewals` — generate a renewal offer for an active policy.
- `GET /api/v1/policies/{policyNumber}/renewals` and `GET /api/v1/policies/{policyNumber}/renewals/{renewalNumber}` — retrieve offers and their status.
- `POST /api/v1/policies/{policyNumber}/renewals/{renewalNumber}/accept` — accept an offer and issue a linked renewal policy.
- `POST /api/v1/policies/{policyNumber}/renewals/{renewalNumber}/decline` — decline with a 10–500 character reason.

The lifecycle scheduler creates one offer automatically when an active policy is within 30 days of expiration; configure the window with `APP_POLICY_RENEWAL_OFFER_DAYS` (1–366). Offers use the latest applied policy version, recalculate the same coverages and risk inputs for another term of the same duration, and expire on the current policy's expiration date. An outstanding scheduled endorsement blocks offer creation; new endorsements withdraw an existing offer so that updated terms can be repriced. Renewal underwriting is not rerun in this demonstration workflow. Declined, expired, and accepted offers are retained as history. On acceptance, the old policy becomes `RENEWED`, a new `BOUND` policy begins the day after the old term, and the new record points back through `renewedFromPolicyNumber`. Renewal policies are created from the offer snapshots and therefore do not have a source quote.

Example `POST /api/v1/policies/{policyNumber}/renewals/{renewalNumber}/decline` body:

```json
{
  "reason": "The customer does not want to renew this policy"
}
```

Cancellation endpoints:

- `POST /api/v1/policies/{policyNumber}/cancellations` — submit a cancellation with `effectiveDate` and a 10–500 character `reason`.
- `GET /api/v1/policies/{policyNumber}/cancellations` — retrieve the cancellation record and estimated refund.

The policy owner, ADMIN, or POLICY_AGENT can create renewal offers, accept/decline offers, and request cancellations. Policy readers can retrieve the records. Cancellation dates must be today or later and within the policy term. A same-day request completes immediately; a future-dated request is scheduled and applied by the lifecycle worker. The estimated refund is the configured premium engine's price for the remaining inclusive days, starting on the cancellation date; this simulation assumes coverage stops at the start of that date and does not model fees, taxes, payment collection, or jurisdictional short-rate rules. A policy can have only one cancellation request, and new endorsements are rejected once cancellation is requested. Pending endorsements effective on or after cancellation are marked cancelled; an earlier pending endorsement must first be applied. Renewal offers are withdrawn when a cancellation is requested. Every request, decision, and lifecycle application is retained in policy records and append-only transactions.

Example `POST /api/v1/policies/{policyNumber}/cancellations` body:

```json
{
  "effectiveDate": "2027-12-01",
  "reason": "The customer sold the insured vehicle"
}
```

## Claims management

- `POST /api/v1/claims` — submit a claim against an insured policy.
- `GET /api/v1/claims?policyNumber=...&status=SUBMITTED&page=0&size=20` — search claims for a policy or, for ADMIN and CLAIMS_ADJUSTER, across policies.
- `GET /api/v1/claims/{claimNumber}` and `GET /api/v1/claims/{claimNumber}/history` — retrieve the claim and append-only claim transactions.
- `POST /api/v1/claims/{claimNumber}/review` — begin adjustment with a review note.
- `POST /api/v1/claims/{claimNumber}/approve` or `/reject` — record an adjuster decision.
- `POST /api/v1/claims/{claimNumber}/settle` and `/close` — record simulated settlement and close a settled claim.

Customers may submit claims only for their own policies and read only their own claims. ADMIN and POLICY_AGENT may submit on behalf of a customer; only ADMIN and CLAIMS_ADJUSTER may search all claims or change claim status. Claim incidents cannot be future dated and must fall within the policy term. Claims can be filed on expired or renewed policies for an incident during that term. If a cancellation is scheduled or completed, incidents must predate its effective date. New claims start in `SUBMITTED`; claims adjusters transition them to `UNDER_REVIEW`, then `APPROVED` with an amount not greater than the request, or `REJECTED`. Approved claims can be marked `SETTLED` with a settlement reference and then `CLOSED`. All decisions and status changes append a separate history record; invalid transitions are rejected.

Settlement is a workflow simulation only: no payment is initiated, and no policy coverage limit or deductible is automatically adjudicated because multiple coverage selections and claim types require adjuster review. Claim documents can be uploaded and retrieved through the document endpoints below.

## Document management

- `POST /api/v1/policies/{policyNumber}/documents` — upload a policy document as multipart form field `file`.
- `GET /api/v1/policies/{policyNumber}/documents` and `GET /api/v1/policies/{policyNumber}/documents/{documentNumber}` — list metadata and download a policy document.
- `POST /api/v1/claims/{claimNumber}/documents` — upload a claim document as multipart form field `file`.
- `GET /api/v1/claims/{claimNumber}/documents` and `GET /api/v1/claims/{claimNumber}/documents/{documentNumber}` — list metadata and download a claim document.

The policy owner can access their own policy documents; customers can access claim documents only for their own claims. Policy and claims staff access follows the existing policy/claim authorization rules. Uploads are limited to 10 MiB and accepted only as PDF, JPEG, or PNG with matching filename extensions and basic file signatures. Metadata (including SHA-256 checksum, uploader, and storage key) is stored in MySQL; file content is stored locally through a `DocumentStorage` abstraction. The default directory is `./data/documents`, configurable with `DOCUMENT_STORAGE_DIRECTORY`; Docker Compose persists it in the `insurance_documents` volume. Back up the database and storage volume together. Downloads are sent as attachments. Files are not virus-scanned, transformed, or deleted through the API; use a managed storage/scanning service for production.

## ACORD-inspired XML claim notices

- `POST /api/v1/integrations/claims` — submit an XML claim notice and receive an XML acknowledgement (`201 Created`).

This demonstration endpoint is available to ADMIN, POLICY_AGENT, and CLAIMS_ADJUSTER roles and routes submitted notices through the same policy-term and claim validation workflow as the REST claims API. The accepted root is `InsuranceClaimNotice`, with exactly one each of `PolicyNumber`, `IncidentDate` (`YYYY-MM-DD`), `Description`, `RequestedAmount`, and `Currency`. Currency must match the policy. The response root is `InsuranceClaimAcknowledgement`; the sample request is [claim-notice.xml](src/main/resources/samples/claim-notice.xml).

The parser rejects DTDs, external entities, unknown/duplicate/nested fields, and payloads over one million characters. XML request bodies are not logged. The XML shape is ACORD-inspired for demonstration only; this project makes no claim of official ACORD certification or compliance. Production integrations need partner-specific schemas, authentication, idempotency, transport controls, and operational monitoring.

## Database schema

The first migration defines customer/address and product/coverage tables. The second adds user accounts and role constraints. The third constrains product types, statuses, and effective date ranges. The fourth adds expiring quotes, premium breakdowns, and JSON snapshots. The fifth adds underwriting cases and append-only decision records. The sixth adds issued policies and append-only lifecycle transactions. The seventh backfills policy snapshots and creates version and endorsement history. The eighth adds renewal offers, cancellation records, policy lineage, and the associated transaction types. The ninth adds claims and append-only claim history. The tenth adds policy/claim document metadata and indexes. Customer signup normalizes email addresses and creates a CUSTOMER account in the same transaction; duplicate email registration fails, and passwords are BCrypt-hashed. Database uniqueness constraints protect against concurrent duplicate registrations, quote assessments, policy issuance, policy versions, cancellation requests, renewal policy links, and claim numbers.

## Testing

Run the full verification with:

```powershell
mvn verify
```

Phase 3 includes unit tests for authentication and ownership rules, plus MVC tests for endpoint role enforcement. Phase 4 tests product state rules, date validation, and product endpoint authorization. Phase 5 tests premium arithmetic/rounding, quote expiration, term and coverage validation, snapshot creation, and quote access control. Phase 6 tests automatic eligibility decisions, hard declines, missing underwriting information, risk-score referrals, invalid rule configuration, quote/case transitions, duplicate and expired assessments, and manual-review decisions. Phase 7 tests approved-quote issuance, quote conversion, duplicate and invalid issuance, customer ownership, activation, expiration, and inclusive effective-date boundaries. Phase 8 tests immediate and scheduled endorsements, premium repricing, required-coverage protection, backdated changes, and endorsement authorization. Phase 9 tests renewal repricing and policy linkage, decline and expiration guards, immediate and scheduled cancellations, refund estimates, pending-endorsement handling, and transaction history. Phase 10 tests claim submission and term checks, cancellation boundaries, adjuster authorization, approval limits, valid and invalid state transitions, settlement, and append-only history. Phase 11 tests local storage path confinement, document signature validation, database failure cleanup, XML structure/value validation, external entity rejection, currency matching, and acknowledgement escaping. Phase 12 adds a Testcontainers MySQL migration and API-spec smoke test, OpenAPI/Swagger documentation, and CI verification including a container-image build. The smoke test skips when Docker is unavailable locally and runs in Docker-enabled CI.

The GitHub Actions workflow verifies pull requests and pushes to `main`. For the complete architecture, ER, lifecycle, endorsement, and quote-to-policy diagrams, see [architecture and workflows](docs/architecture-and-workflows.md). Repository-specific contributor guidance is in [AI_DEVELOPMENT.md](AI_DEVELOPMENT.md).

The Docker runtime uses a non-root UID (10001). The named document-storage volume is mounted at `/app/data/documents`; preserve it and the MySQL volume together during backup/restore.

## Scope and assumptions

The implementation is a demonstration foundation, not a production-ready insurance or actuarial system. Pricing, eligibility, cancellation refunds, document scanning/storage operations, regulatory, and jurisdiction-specific behavior are explicitly simplified and documented. The XML example is ACORD-inspired and does not imply certification or compliance.
