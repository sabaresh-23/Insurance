# Architecture and workflows

The diagrams describe the implemented modular monolith and its demonstration workflows. They are implementation guides, not regulatory, actuarial, or ACORD conformance claims.

## System architecture

```mermaid
flowchart TB
    Clients[REST and XML clients] --> Security[JWT authentication and role authorization]
    Security --> API[Versioned Spring MVC APIs]
    API --> Customer[Customer module]
    API --> Product[Product and coverage module]
    API --> Quote[Quote and premium module]
    API --> Underwriting[Underwriting module]
    API --> Policy[Policy lifecycle module]
    API --> Claims[Claims module]
    API --> Documents[Document module]
    API --> Integration[External integration adapters]
    Customer --> Persistence[Spring Data JPA and Hibernate]
    Product --> Persistence
    Quote --> Persistence
    Underwriting --> Persistence
    Policy --> Persistence
    Claims --> Persistence
    Documents --> Persistence
    Integration --> Claims
    Persistence --> Database[(MySQL)]
    Documents --> Storage[DocumentStorage port]
    Storage --> Local[Local filesystem adapter]
    Migrations --> Database
    API --> Health[Actuator health probes]
```

The modules run in one Spring Boot process and share a MySQL database, while keeping APIs, business services, and repositories grouped by capability. Document bytes use a storage port so a cloud-backed implementation can replace local storage without changing document workflows. External insurance formats are translated at the integration boundary before calling domain services.

## Entity relationship overview

```mermaid
erDiagram
    CUSTOMER ||--o{ CUSTOMER_ADDRESS : has
    CUSTOMER ||--o| USER_ACCOUNT : authenticates
    CUSTOMER ||--o{ INSURANCE_QUOTE : requests
    INSURANCE_PRODUCT ||--o{ INSURANCE_QUOTE : prices
    INSURANCE_PRODUCT ||--o{ PRODUCT_COVERAGE : configures
    COVERAGE ||--o{ PRODUCT_COVERAGE : included_in
    INSURANCE_QUOTE ||--o| UNDERWRITING_CASE : assessed_by
    UNDERWRITING_CASE ||--o{ UNDERWRITING_DECISION : records
    INSURANCE_QUOTE ||--o| INSURANCE_POLICY : may_issue
    CUSTOMER ||--o{ INSURANCE_POLICY : owns
    INSURANCE_PRODUCT ||--o{ INSURANCE_POLICY : insures
    INSURANCE_POLICY ||--o{ POLICY_TRANSACTION : records
    INSURANCE_POLICY ||--o{ POLICY_VERSION : versions
    INSURANCE_POLICY ||--o{ POLICY_ENDORSEMENT : changes
    POLICY_VERSION ||--o| POLICY_ENDORSEMENT : created_for
    INSURANCE_POLICY ||--o{ POLICY_RENEWAL : offers
    INSURANCE_POLICY ||--o| POLICY_CANCELLATION : cancels
    INSURANCE_POLICY ||--o{ INSURANCE_CLAIM : covers
    INSURANCE_CLAIM ||--o{ CLAIM_TRANSACTION : tracks
    INSURANCE_POLICY ||--o{ INSURANCE_DOCUMENT : attaches
    INSURANCE_CLAIM ||--o{ INSURANCE_DOCUMENT : attaches
```

Quote inputs, product terms, selected coverages, and policy snapshots are stored as JSON snapshots to preserve the data used for business decisions. The ER view omits those document-shaped fields and focuses on relational ownership and append-only history. A policy document is associated with a policy; a claim document is associated with a claim, enforced by the document table's reference constraint.

## Policy lifecycle

```mermaid
stateDiagram-v2
    [*] --> BOUND: issue approved quote for a future term
    [*] --> ACTIVE: issue approved quote for a current term
    BOUND --> ACTIVE: effective start reached
    BOUND --> EXPIRED: term ended before activation scan
    ACTIVE --> EXPIRED: inclusive term ended
    ACTIVE --> CANCELLED: cancellation effective
    ACTIVE --> RENEWED: renewal accepted
    EXPIRED --> [*]
    CANCELLED --> [*]
    RENEWED --> [*]
```

`DRAFT`, `QUOTED`, and `PENDING_APPROVAL` are part of the broader status vocabulary but are not issuance states in the current implemented quote-to-policy flow. A renewal creates a separate linked policy; the expiring policy becomes `RENEWED`, and the new policy starts `BOUND`.

## Endorsement workflow

```mermaid
flowchart TD
    Request[Customer or policy staff submits change] --> Auth{Authorized for policy?}
    Auth -->|No| Deny[Reject request]
    Auth -->|Yes| Validate[Validate policy state, term, date, and requested changes]
    Validate --> Valid{Valid?}
    Valid -->|No| Reject[Reject without changing policy history]
    Valid -->|Yes| Snapshot[Read latest policy version]
    Snapshot --> Reprice[Recalculate premium for remaining term]
    Reprice --> Create[Append endorsement and immutable policy version]
    Create --> SameDay{Effective today?}
    SameDay -->|Yes| Apply[Apply new version and append policy transaction]
    SameDay -->|No| Schedule[Keep version scheduled]
    Schedule --> Worker[Lifecycle scheduler reaches effective date]
    Worker --> Apply
```

Existing versions and transaction records are retained. The change is applied immediately on its effective date or by the lifecycle scheduler for a future effective date.

## Quote-to-policy sequence

```mermaid
sequenceDiagram
    actor Customer
    participant QuoteAPI as Quote API
    participant Quotes as Quote service
    participant Pricing as Premium engine
    participant DB as MySQL
    actor Underwriter
    participant UW as Underwriting service
    participant PolicyAPI as Policy API
    participant Policies as Policy service

    Customer->>QuoteAPI: Submit product, term, risk, and coverages
    QuoteAPI->>Quotes: Validate and create quote
    Quotes->>Pricing: Calculate premium
    Pricing-->>Quotes: Premium breakdown
    Quotes->>DB: Save quote snapshots (PENDING_UNDERWRITING)
    DB-->>Quotes: Quote persisted
    Quotes-->>Customer: Quote number and estimate
    Underwriter->>UW: Assess quote
    UW->>DB: Save assessment and decision history
    UW-->>Underwriter: Approved, declined, or manual review
    Customer->>PolicyAPI: Request issuance for approved quote
    PolicyAPI->>Policies: Issue transactionally
    Policies->>DB: Lock and validate quote
    Policies->>DB: Save policy, initial version, and transaction
    DB-->>Customer: ACTIVE or BOUND policy
```

## Operational references

- [Project setup, API conventions, and assumptions](../README.md)
- [AI-assisted development and contribution guidance](../AI_DEVELOPMENT.md)
- OpenAPI JSON: `/v3/api-docs`
- Swagger UI: `/swagger-ui/index.html`
