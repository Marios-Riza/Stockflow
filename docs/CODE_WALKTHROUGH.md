# StockFlow code walkthrough

Read these files in the order below. They illustrate the actual architecture, not a second application.

## 1. Data model and migrations
- `model/Product.java`: JPA entity, primary key, private fields, getters/setters, category relationship, calculated low-stock property and archive flag.
- `model/SalesOrder.java` and `SalesOrderItem.java`: one-to-many order items, many-to-one customer/product foreign keys, snapshot price and product labels.
- `src/main/resources/db/migration/`: Flyway runs numbered SQL migrations in order. Never edit migrations already applied to a database. Add a new migration.
- Monetary calculations use BigDecimal instead of double on the Java server.

## 2. HTTP to database
`ProductController` receives requests and validates `ProductRequest`, a Java record DTO. `ProductService` owns business logic. `ProductRepository` extends JpaRepository and JpaSpecificationExecutor. Spring creates the repository implementation, and Hibernate maps database rows to Java entities.
Constructor injection provides dependencies rather than instantiating them manually. This makes it possible to substitute mocks in tests.

## 3. Orders and concurrency
Read `SalesOrderService.create`. Lock product rows using SELECT FOR UPDATE, verify availability, create the order, decrement stock and record movements in one transaction. Locking product IDs in sorted order reduces deadlock risk. A failed operation rolls back. Cancelling an eligible sales order restores stock once. `PurchaseOrderService.updateStatus` increases stock only on receipt. Repeating the same status returns the existing result. This is status-operation idempotency, not yet full create-order idempotency.

## 4. Authentication versus authorization
`AuthService` hashes passwords with BCrypt, issues signed JWTs and stores revocable session IDs. `SecurityConfig` validates JWTs and restricts routes by role. `SessionVerifier` checks that the account and session are still active. `CurrentUser` and `SalesOrderController` enforce ownership, so a customer cannot simply change the customer ID to read or create another person's order. JWTs are signed, not encrypted. Browser sessionStorage is still readable by JavaScript; production hardening is pending.

## 5. Inventory audit
`StockMovementService.record` requires an existing transaction. It stores before, change and after quantities plus actor and order IDs. The movement report resolves current actor account labels; historical rows without actor IDs cannot be attributed retrospectively. Archive is a boolean, not deletion or a stock movement.

## 6. React
`App.tsx` controls the signed-in workspace and role-specific navigation. `api.ts` wraps fetch, bearer headers, JSON and multipart requests. useState stores changing UI values; useEffect synchronizes data with the API or browser storage; AbortController cancels outdated read requests. `Records.tsx` reuses a component for several entity forms. `Storefront.tsx` stores quantities in the cart, but the backend validates price and stock.

## 7. New reporting and images
`ReportController` passes dates to `ReportService`, which uses parameterized SQL with NamedParameterJdbcTemplate. COUNT, SUM, GROUP BY and JOIN aggregate data in PostgreSQL rather than sending all order rows to the browser. The report uses a repeatable-read transaction for a consistent snapshot; inclusive dates are implemented as a half-open UTC timestamp range. Delivered sales use updated_at because DELIVERED is terminal, received purchases use received_at. Current inventory is valued at retail prices, not acquisition cost. No profit, tax, payment or accounting claims are made.
`ProductImageController` accepts a multipart file. `ProductImageService` verifies the actual image format, limits bytes and decoded pixel count, re-encodes and saves image bytes to PostgreSQL in a separate table. A foreign key removes the image when an unused product is deleted. Public GET requests hide archived images. `cart.ts` keeps account-scoped product IDs and quantities in localStorage. It is not authoritative; checkout still validates stock.

## Practice for an interview
1. Follow a POST /api/orders request from React to PostgreSQL and back.
2. Explain why @Transactional and SELECT FOR UPDATE are different and why both matter.
3. Explain how a cancelled order is different from a deleted product or archived product.
4. Explain what happens if a customer attempts an administrator-only route.
5. Explain why delivered order totals and received purchase totals do not determine profit.
6. Explain what the reporting SQL GROUP BY and JOIN do.
7. Explain why the image upload validates decoded content instead of trusting a filename.

## 8. UI architecture and accessibility
`navigation.ts` defines role-specific page groups, URL slugs and a safe fallback for an unknown or unauthorized hash. `App.tsx` listens for the browser hashchange event and updates React state, so refresh and browser Back/Forward keep navigation in sync. The frontend role check is for presentation, not security. `Confirm.tsx` uses a React context to share one asynchronous confirmation dialog between components. The caller awaits a boolean before sending a mutation. Native dialog.showModal supplies modal focus behavior; Escape and Cancel resolve false. `Icons.tsx` reuses SVG paths instead of loading a new package. Shared CSS variables, Grid, Flexbox, media queries and reduced-motion preferences provide consistent presentation across desktop and mobile.

## 9. Reliability and security hardening
V14 adds product version numbers and a unique partial index on sales order customer, request actor and UUID key. `@Version` tracks entity updates; the product edit DTO must provide the version it read. The locked service compares it before changing quantity or metadata, returning HTTP 409 for stale data and 428 for missing versions. Existing orders still use row locks. `SalesOrderService.create` checks the stored key after locking the customer, before stock validation. Matching items return the current existing order; mismatched items return 409. Keys are optional for backwards-compatible API callers, but the customer checkout always sends one and retains unresolved requests in localStorage. Do not retry unkeyed order creation automatically. Staff order creation and purchase order creation are not yet keyed in the UI. `AuthRateLimiter` counts requests in fixed 60-second windows per direct client IP (60 logins, 10 registrations) and IP/email pair (8 logins); both successful and failed logins count. HTTP 429 carries Retry-After: 60. This is bounded, single-process throttling, not distributed protection. Reverse proxies may cause shared IP buckets; production requires trusted proxy or gateway configuration. JWT bearer tokens remain in sessionStorage, with 30-minute expiry and database-backed revocation. No cookie migration or refresh tokens were added. Use HTTPS, a stable secret and production security headers at deployment.

## 10. Automated testing
Read `src/test/java/com/stockflow/service/SalesOrderServiceTest.java`. JUnit's @Test identifies a test; @BeforeEach creates fresh inputs. Mockito's @Mock replaces repositories and the audit service, and @InjectMocks constructs the service under test with those dependencies. when(...).thenReturn(...) controls a dependency response. assertThrows checks the exception, assertEquals checks actual state, and verify checks that a collaborator was called (or never called). Unit tests do not prove that transaction rollback or database locks work; the opt-in @SpringBootTest suite uses actual PostgreSQL and separate threads for that purpose. A mutable Clock avoids waiting for a real minute in the rate-limit unit tests. See [TESTING.md](TESTING.md) for running both suites.

## 11. API documentation
`OpenApiConfig.java` declares metadata and the bearer JWT security scheme. `@Tag` groups controllers; `@Operation` describes purpose and roles; `@ApiResponse` documents status codes; `@Parameter(hidden = true)` keeps server-injected JWT parameters out of the public interface. Springdoc generates the OpenAPI contract at runtime. Swagger UI reads that contract and can send real HTTP requests; it does not bypass Spring Security. `STOCKFLOW_DOCS_ENABLED=true` opts into local documentation. See [API.md](API.md) and [ARCHITECTURE.md](ARCHITECTURE.md).

## 12. Docker and continuous integration
The root Dockerfile uses a multi-stage build: a Java 21 JDK builds a JAR, then a smaller JRE image runs it as a non-root user. The frontend Dockerfile builds static React assets using Node, then serves them using Nginx. `compose.yaml` configures the three services, health checks, private network, loopback-only ports and a persistent PostgreSQL volume. Nginx proxies `/api/` to the backend service name. `.github/workflows/ci.yml` runs all Java tests against disposable PostgreSQL, compiles React, builds containers and smoke-tests the assembled stack. The pipeline is continuous integration, not automatic production deployment. See [DOCKER.md](DOCKER.md).
