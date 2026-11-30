# StockFlow architecture

## System overview

```mermaid
flowchart TD
    U[Customer / manager / administrator] --> UI[React + TypeScript frontend]
    UI -->|HTTP JSON / multipart + JWT| SEC[Spring Security and session verification]
    SW[Swagger UI - optional] -->|HTTP requests + JWT| SEC
    SEC --> CTRL[REST controllers / DTO validation]
    CTRL --> SVC[Business services / transactions]
    SVC --> JPA[Spring Data JPA / Hibernate]
    SVC --> SQL[JdbcTemplate / reporting and images]
    JPA --> DB[(PostgreSQL)]
    SQL --> DB
    F[Flyway migrations V1-V14] --> DB
```

The frontend uses role-specific navigation; security remains on the backend. Controllers validate inputs, services implement business rules, repositories and parameterized SQL read/write PostgreSQL. Flyway manages schema evolution. Development uses Vite on port 5173 with an API proxy to Spring Boot on 8080.

## Relational data model

The diagram shows physical foreign-key relationships and key fields, not every column.

```mermaid
erDiagram
    CATEGORIES o|--o{ PRODUCTS : categorizes
    PRODUCTS ||--o| PRODUCT_IMAGES : has
    CUSTOMERS ||--o{ SALES_ORDERS : places
    SALES_ORDERS ||--|{ SALES_ORDER_ITEMS : contains
    PRODUCTS ||--o{ SALES_ORDER_ITEMS : referenced_by
    SUPPLIERS ||--o{ PURCHASE_ORDERS : supplies
    PURCHASE_ORDERS ||--|{ PURCHASE_ORDER_ITEMS : contains
    PRODUCTS ||--o{ PURCHASE_ORDER_ITEMS : referenced_by
    CUSTOMERS o|--o| USER_ACCOUNTS : linked_profile
    USER_ACCOUNTS ||--o{ LOGIN_SESSIONS : authenticates
    USER_ACCOUNTS o|--o{ SALES_ORDERS : request_actor
    USER_ACCOUNTS o|--o{ STOCK_MOVEMENTS : performed_by
    PRODUCTS {
      bigint id PK
      bigint category_id FK
      string sku UK
      decimal price
      int quantity
      int low_stock_threshold
      boolean archived
      bigint version
    }
    CATEGORIES {
      bigint id PK
      string name
    }
    PRODUCT_IMAGES {
      bigint product_id PK,FK
      string content_type
      bytea image_data
    }
    CUSTOMERS {
      bigint id PK
      string email
      boolean active
    }
    SUPPLIERS {
      bigint id PK
      string email
      boolean active
    }
    SALES_ORDERS {
      bigint id PK
      bigint customer_id FK
      bigint request_actor_id FK
      string request_key
      string status
      decimal total
    }
    SALES_ORDER_ITEMS {
      bigint id PK
      bigint order_id FK
      bigint product_id FK
      string product_sku
      string product_name
      int quantity
      decimal unit_price
    }
    PURCHASE_ORDERS {
      bigint id PK
      bigint supplier_id FK
      string status
      decimal total
    }
    PURCHASE_ORDER_ITEMS {
      bigint id PK
      bigint order_id FK
      bigint product_id FK
      int quantity
      decimal unit_cost
    }
    USER_ACCOUNTS {
      bigint id PK
      bigint customer_id FK,UK
      string email
      string password_hash
      string role
      boolean active
    }
    LOGIN_SESSIONS {
      string id PK
      bigint user_id FK
      timestamp expires_at
    }
    STOCK_MOVEMENTS {
      bigint id PK
      bigint product_id
      bigint order_id
      bigint actor_user_id FK
      string type
      int quantity_before
      int quantity_change
      int quantity_after
    }
```

Stock movements retain product IDs, names and SKUs as historical snapshots; product_id is deliberately not a physical FK so history survives deleting an unused product. order_id is a contextual reference to either a sales or purchase order, distinguished by movement type, not a physical FK. Order items snapshot product names and prices but keep restrictive product FKs. The unique partial sales request index uses customer_id, request_actor_id and request_key. Categories are optional; customer accounts link to exactly one customer profile, staff accounts do not.

## Checkout transaction

```mermaid
sequenceDiagram
    participant R as React
    participant C as Controller
    participant S as SalesOrderService
    participant D as PostgreSQL
    R->>C: POST /api/orders + Idempotency-Key + JWT
    C->>C: Validate request and customer ownership
    C->>S: create(request, actorId, key)
    S->>D: Lock customer row and look up key
    alt Existing matching order
        D-->>S: Existing order
    else New order
        S->>D: Lock product rows in sorted ID order
        S->>S: Validate stock and archive status
        S->>D: Save order, deduct stock, insert movements
    end
    S-->>C: Order response after commit
    C-->>R: HTTP 201 + order JSON
```

A failure rolls back the transaction. Repeating a matching key returns the existing order; cancellation restores reserved stock once. Purchases increase stock only when marked received. The version field prevents stale product editors from overwriting stock after concurrent changes.
