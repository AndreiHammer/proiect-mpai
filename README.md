# Online Store with Configurable Promotions (`proiect-mpai`)

A Java 25 / Spring Boot 4.2.0 online store built for the **Modele de proiectare a aplicațiilor de întreprindere** (MPAI, 2026–2027) Master's course — Topic 3 (*Magazin online cu promoții configurabile*).

The core of the project is a database-driven promotion engine that can stack or isolate discounts dynamically at runtime, paired with per-user carts, transactional checkout, order lifecycle management, and separate MVC and REST security chains.

Course requirements covered:
- **Java 25** (with Virtual Threads enabled)
- **4-layer architecture** (`model`, `repository`, `service`, `presentation`)
- **Dual database support** via Spring profiles: **H2** (`MODE=PostgreSQL` in-memory) and **PostgreSQL 17**
- **Liquibase migrations (`001`–`009`)** with startup seed data (products, promotions, users, and demo orders)
- **7 design patterns** (Specification + 6 creational, structural, and behavioral patterns)

## What It Does

**Catalog and filtering.** Products are filtered at the database level using Spring Data JPA `Specification<Product>` (by category, price range, keyword, and stock availability) and paginated with a default page size of `12` (max `100`). Customers only see stock status pills (`In Stock`, `Low Stock`, `Out of Stock`) rather than exact inventory counts, while admins see the real numbers.

**Configurable promotion engine.** Promotions are stored in the database and evaluated dynamically. The engine supports `PERCENTAGE`, `BUY_TWO_GET_ONE` (2+1 free), and `THRESHOLD` rules, with optional `ProductCategory` targeting, minimum order thresholds, priority ordering, an active toggle, and an `isBundlePromotion` flag that controls whether a promotion can stack with others or runs exclusively.

**Money precision.** Monetary values use an `@Embeddable` `Money` value object (`BigDecimal` at scale 2 with `RoundingMode.HALF_UP` and `CurrencyCode` `RON` / `EUR`) across entities, specifications, and services, serialized in JSON as `MoneyDto` (`{"amount": "100.00", "currency": "RON"}`).

**Carts and transactional checkout.** Each customer has a persistent cart in the database, with a live discount breakdown before placing an order. Checkout supports optional immediate payment (`payNow`), generates `Clock`-backed order numbers (`ORD-YYYYMMDD-XXXXXXXXXXXX`), decrements stock atomically in `productId` order to avoid deadlocks, and restores stock atomically if an order is cancelled.

**Split security for MVC and REST.** Spring Security is configured with three `SecurityFilterChain` beans:
- `@Order(1)` opens `/h2-console/**` only when the `h2` profile is active.
- `@Order(2)` secures `/api/**` statelessly (`SessionCreationPolicy.STATELESS`) with HTTP Basic auth and RFC 7807 `ProblemDetail` JSON errors (`401` / `403`).
- `@Order(3)` handles the Thymeleaf MVC UI with stateful `formLogin`, CSRF protection, `HttpOnly` / `SameSite=Lax` session cookies, and role-aware redirects (`ADMIN` vs. `CUSTOMER`).

**Admin workspace.** Admins get a 5-tab interface (`Products | Promotions | Orders | Carts | Audit Log`) to manage products and promotions, inspect customer carts, transition orders, and browse audit and low-stock events.

**Post-commit audit and low-stock alerts.** Order actions publish domain events through `ApplicationEventPublisher`, handled in `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` using `REQUIRES_NEW` transactions. If a checkout drops a product's `stockQuantity` to `<= 3`, a `LOW_STOCK_ALERT` is recorded automatically.

**Concurrency and pagination details.** `Product` and `CustomerOrder` use `@Version` optimistic locking. Order pagination runs a 2-step ID-page query followed by `@EntityGraph` fetching so Hibernate doesn't fall back to in-memory pagination (`HHH90003004`). Concurrent registration or uniqueness races throw `DuplicateResourceException`, which maps to `409 Conflict`.

## Tech Stack

| Layer / Area | Technology |
|---|---|
| **Language & Runtime** | Java 25, Spring Boot `4.2.0` (Virtual Threads, `open-in-view: false`, `ddl-auto: validate`) |
| **Web & Templating** | Spring MVC, Thymeleaf, `thymeleaf-extras-springsecurity6`, Bean Validation |
| **API Docs** | `springdoc-openapi` `3.3.0` (OpenAPI 3 + Swagger UI) |
| **Security** | Spring Security (`BCryptPasswordEncoder`, 3 `SecurityFilterChain`s) |
| **Data & Migrations** | Spring Data JPA (Hibernate), Liquibase (`001`–`009` declarative YAML changelogs) |
| **Databases** | PostgreSQL 17 (`postgres` profile), H2 in-memory `MODE=PostgreSQL` (`h2` / `test` profile, `developmentOnly`) |
| **Build & Containers** | Gradle (`9.9.3` wrapper), Lombok, Google Jib `3.5.5`, Docker Compose |
| **Testing** | JUnit 5, Mockito, Spring Boot Test (`@DataJpaTest`, `@SpringBootTest`, `MockMvc`, Security Test) |

## Project Structure

```text
com.csie.proiectmpai
├── audit                          # JPA Auditing (AuditAware resolving SecurityContextHolder)
├── config                         # SecurityConfig (3 filter chains), OpenApiConfig (Swagger + Basic Auth), TimeConfig (Clock bean)
├── exception                      # DuplicateResourceException (409 Conflict)
├── model
│   ├── valueobject                # @Embeddable Money (CurrencyCode, HALF_UP scale 2)
│   ├── entity                     # BaseEntity + Product, Promotion, CartItem, CustomerOrder, OrderItem, AuditEvent, User
│   ├── dto                        # MoneyDto, PageResponseDto<T>, ProductDto, PromotionDto, CartSummaryDto, OrderDto, etc.
│   ├── form                       # CatalogFilterForm, CheckoutForm, ProductForm, PromotionForm, RegistrationForm
│   ├── enumtype                   # CurrencyCode, ProductCategory, PromotionType, OrderStatus, OrderAction, AuditEventType, UserRole
│   └── specification              # ProductSpecification, PromotionSpecification (Spring Data JPA Specification<T>)
├── repository                     # ProductRepository, PromotionRepository, CartItemRepository, CustomerOrderRepository, AuditEventRepository, UserRepository
├── service
│   ├── MpaiShopMapper.java        # Entity <-> DTO/Form mapping using @Builder
│   ├── ProductService.java        # Paginated catalog, filtering & Admin CRUD
│   ├── PromotionService.java      # Promotion eligibility, pricing & Admin CRUD
│   ├── CartService.java           # User-scoped cart operations & Admin cart inspection
│   ├── CheckoutFacade.java        # Transactional order placement & stock decrement
│   ├── OrderService.java          # 2-step paginated orders, state transitions & stock restoration
│   ├── AuditService.java          # Paginated audit & customer-filtered event queries
│   ├── UserService.java           # Customer registration & paginated customer listing
│   ├── CustomUserDetails*.java    # Spring Security UserDetails & UserDetailsService
│   ├── promotion                  # Decorator pattern (CartPricing, BaseCartPricing, PromotionDecorator, 3 decorators)
│   │   └── factory                # Factory Method pattern (PromotionDecoratorFactory, 3 factories, PromotionFactoryProvider)
│   ├── state                      # State pattern (OrderState, 5 concrete states, OrderStateResolver)
│   └── observer                   # Observer pattern (OrderObserver, OrderEventPublisher, AuditLogOrderObserver, LowStockAlertObserver)
├── presentation
│   ├── controller                 # MVC Thymeleaf controllers (Catalog, Cart, Order, Admin, Auth)
│   ├── rest                       # REST API controllers (/api/mpai/shop/**)
│   └── advice                     # GlobalModelAttributes, GlobalExceptionHandler (MVC), ApiExceptionHandler (RFC 7807 ProblemDetail)
└── utils                          # Constants, PaginationUtils (default 12, max 100), ShopUtils
```

Resources under `src/main/resources`:
- `application.yml`, `application-h2.yml`, `application-postgres.yml`
- `db/changelog/db.changelog-master.yaml` & `changes/001`–`009`
- `templates/` (`catalog.html`, `cart.html`, `orders.html`, `order-detail.html`, `login.html`, `register.html`, `error.html`, `fragments/layout.html`, `admin/*.html`)
- `static/css/styles.css`

## Design Patterns

| # | Pattern | Category | Where | How it's used |
|---|---|---|---|---|
| 1 | **Specification** | **Mandatory** | `model.specification.ProductSpecification`, `PromotionSpecification` | Composable DB-level Criteria predicates (`and`/`or`/`not`) for catalog filtering and promotion eligibility via `JpaSpecificationExecutor`. |
| 2 | **Builder** | Creational | `model.entity.*`, `model.dto.*`, `service.MpaiShopMapper` | Fluent construction of domain entities, DTOs, and Entity ↔ DTO mappings via Lombok `@Builder`. |
| 3 | **Factory Method** | Creational | `service.promotion.factory.*` (`PromotionDecoratorFactory`, 3 concrete factories, `PromotionFactoryProvider`) | Creates the matching promotion decorator for each `Promotion` entity type via an `EnumMap` registry. |
| 4 | **Decorator** | Structural | `service.promotion.*` (`CartPricing`, `BaseCartPricing`, `PromotionDecorator`, 3 concrete decorators) | Wraps base cart pricing dynamically to stack active promotions and build an itemized discount breakdown. |
| 5 | **Facade** | Structural | `service.CheckoutFacade` | Single transactional entry point for checkout (validation → pricing → atomic stock decrement → order save → cart clear → event publication → optional `payNow`). |
| 6 | **State** | Behavioral | `service.state.*` (`OrderState`, 5 concrete states, `OrderStateResolver`) | Enforces order lifecycle transitions (`NEW`, `PAID`, `SHIPPED`, `DELIVERED`, `CANCELLED`), role-filtered `allowedActions`, and invalid-transition errors. |
| 7 | **Observer** | Behavioral | `service.observer.*` (`OrderObserver`, `OrderEventPublisher`, `AuditLogOrderObserver`, `LowStockAlertObserver`) | Dispatches post-commit `OrderEvent`s to decoupled observers that write `AuditEvent`s and `LOW_STOCK_ALERT`s (`stockQuantity <= 3`) in `REQUIRES_NEW` transactions. |

### Promotion Pipeline

```mermaid
flowchart TD
    Ctx["PricingContext (items, categories, subtotal)"] --> Spec["1. Specification: PromotionSpecification (active + category + minOrderAmount)"]
    Spec --> Sort["Sorted by priority ASC, id ASC"]
    Sort --> Rule{"isBundlePromotion?"}
    Rule -- "true (stackable)" --> Factory["2. Factory Method: PromotionFactoryProvider"]
    Rule -- "false (exclusive)" --> First{"First applied?"}
    First -- "yes" --> Factory
    First -- "no" --> Skip["Skip exclusive promotion"]
    Factory --> Dec["3. Decorator Chain: Threshold( Percentage( BuyTwoGetOne( BaseCartPricing ) ) )"]
    Dec --> Out["PricingBreakdown (subtotal, appliedDiscounts, totalDiscount, finalTotal)"]
```

**Example of stacking in practice:**
- Cart: `3 × Clean Code` (`BOOKS`, `100.00 RON`) + `1 × Wireless ANC Headphones` (`ELECTRONICS`, `200.00 RON`) → **Subtotal: `500.00 RON`**
  1. `priority = 1` — **2+1 Free on Books** (`BuyTwoGetOneDecorator`): 1 free unit → **`-100.00 RON`** *(remaining: `400.00 RON`)*
  2. `priority = 2` — **15% Off Electronics** (`PercentageDiscountDecorator`): 15% of `200.00 RON` → **`-30.00 RON`** *(remaining: `370.00 RON`)*
  3. `priority = 3` — **50 RON Off Cart ≥ 300 RON** (`ThresholdDiscountDecorator`): `370.00 >= 300.00` → **`-50.00 RON`** *(remaining: `320.00 RON`)*
- **Result:** Total Discounts = **`-180.00 RON`**, Final Total = **`320.00 RON`**.

### Order Lifecycle

```mermaid
stateDiagram-v2
    [*] --> NEW : Checkout
    NEW --> PAID : PAY (Customer / Admin)
    NEW --> CANCELLED : CANCEL (Customer / Admin)
    PAID --> SHIPPED : SHIP (Admin)
    PAID --> CANCELLED : CANCEL (Customer / Admin)
    SHIPPED --> DELIVERED : DELIVER (Admin)
    DELIVERED --> [*]
    CANCELLED --> [*]
```

## Running the App

**Prerequisites:** Java 25, plus Docker and Docker Compose if you want to run PostgreSQL or the containerized stack.

> [!NOTE]
> `src/main/resources/application.yml` intentionally omits `spring.profiles.default` so deployments fail fast if database configuration is missing. Always specify `--spring.profiles.active=h2` or `--spring.profiles.active=postgres`.

### Option 1: Local with H2 In-Memory (Fastest)

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=h2"
```
On Linux/macOS, use `./gradlew bootRun --args="--spring.profiles.active=h2"`.

- **App URL:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html` (OpenAPI JSON at `http://localhost:8080/v3/api-docs`)
- **H2 Console:** `http://localhost:8080/h2-console` (`JDBC URL`: `jdbc:h2:mem:mpaidb`, User: `sa`, Password: empty)
- **Demo Account Hints:** Shown automatically on `/login` (`app.demo.enabled: true` in `application-h2.yml`).

### Option 2: Local App + PostgreSQL in Docker

1. Start PostgreSQL 17 (`mpai_shop`, user `mpai`, password `mpai` on port `5432`):
   ```powershell
   docker compose -f docker/docker-compose.yml --profile postgres up -d postgres
   ```
2. Run the app locally with the `postgres` profile:
   ```powershell
   .\gradlew.bat bootRun --args="--spring.profiles.active=postgres"
   ```

### Option 3: Full Docker Compose Stack (Google Jib)

1. Build the local Docker image (`andreihammer/proiect-mpai:latest`):
   ```powershell
   .\gradlew.bat jibDockerBuild
   ```
2. Start PostgreSQL and the app together:
   ```powershell
   docker compose -f docker/docker-compose.yml --profile postgres up
   ```
`docker/docker-compose.yml` also defines an `h2` profile (`--profile h2 up`), though `com.h2database:h2` and `spring-boot-h2console` are scoped as `developmentOnly` in `build.gradle` to keep production Jib images free of H2. Use Option 1 when running with H2.

### Demo Accounts & Seed Data

On startup, Liquibase seeds 10 products across 4 categories (`BOOKS`, `ELECTRONICS`, `HOME`, `ACCESSORIES`), 5 promotions, 3 demo orders, and 3 user accounts:

| Username | Password | Role | Notes |
|---|---|---|---|
| `admin` | `admin` | `ADMIN` | Redirects to `/admin/products` on login |
| `andreiciocan` | `andreiciocan` | `CUSTOMER` | Seeded with demo orders (`ORD-DEMO-0001`, `ORD-DEMO-0003`) |
| `mateiciobanu` | `mateiciobanu` | `CUSTOMER` | Seeded with demo order (`ORD-DEMO-0002`) |

## Web UI & REST API Reference

### MVC Routes (Thymeleaf)

| Route | Access | Description |
|---|---|---|
| `GET /`, `GET /catalog` | Public | Paginated & filterable product catalog + active promotions banner |
| `GET/POST /login`, `GET/POST /register` | Public | Authentication & customer registration |
| `GET /cart`, `POST /cart/{add,update,remove,clear,checkout}` | `CUSTOMER` | Shopping cart, live promotion breakdown & checkout |
| `GET /orders`, `GET /orders/{id}`, `POST /orders/{id}/action` | `CUSTOMER` / `ADMIN` | Paginated order history (admin `?userId=` filter) & state actions |
| `GET/POST /admin/products`, `/admin/promotions` | `ADMIN` | Paginated catalog & promotion management |
| `GET /admin/carts`, `GET /admin/audit` | `ADMIN` | Paginated customer cart inspector & full audit/low-stock log |

### REST API (`/api/mpai/shop/**`)

Interactive docs are served at `/swagger-ui.html` (OpenAPI 3 spec at `/v3/api-docs`) — click **Authorize** and sign in with HTTP Basic credentials (such as `admin`/`admin` or `andreiciocan`/`andreiciocan`).

All `/api/**` endpoints use stateless HTTP Basic Auth (`SessionCreationPolicy.STATELESS`), return paginated `PageResponseDto<T>` (`?page=0&size=12`, max `100`), serialize money as `MoneyDto` (`{"amount": "100.00", "currency": "RON"}`), and return **RFC 7807 `ProblemDetail`** (`application/problem+json`) errors for `400`/`401`/`403`/`404`/`409`/`500`.

| Endpoint Group | Endpoints | Access |
|---|---|---|
| **Products** | `GET /products`, `GET /products/{id}`, `GET /products/filter` | Public |
| **Promotions** | `GET /promotions`, `GET /promotions/active` | Public |
| **Cart** | `GET /cart`, `GET /cart/count`, `POST /cart/items`, `PUT /cart/items/{cartItemId}`, `DELETE /cart/items/{cartItemId}`, `DELETE /cart`, `POST /cart/checkout` | `CUSTOMER` |
| **Orders** | `GET /orders`, `GET /orders/{orderId}`, `GET /orders/{orderNumber}/by-number`, `POST /orders/{orderId}/actions/{action}`, `GET /orders/customer/{orderId}/audit` | `CUSTOMER` / `ADMIN` |
| **Order Audit (All)** | `GET /orders/{orderId}/audit`, `GET /orders/audit` | `ADMIN` |
| **Admin** | `GET/POST /admin/products`, `GET/PUT/DELETE /admin/products/{id}`, `GET/POST /admin/promotions`, `GET/PUT/DELETE /admin/promotions/{id}`, `PATCH /admin/promotions/{id}/toggle`, `GET /admin/audit`, `GET /admin/carts` | `ADMIN` |

## Testing

Run the full test suite (uses `src/test/resources/application.yml` with the `h2` profile):

```powershell
.\gradlew.bat test
```

The suite has **27 test classes** split across three layers:
- **Unit tests:** Coverage for all 7 design patterns (`SpecificationTest`, `PromotionDecoratorAndFactoryTest`, `OrderStateTest`, `OrderObserverTest`, `BuilderMappingTest`), plus `MoneyTest`, `FormValidationTest`, `PageResponseDtoTest`, and `PaginationUtilsTest`.
- **Repository slices (`@DataJpaTest`):** `ProductRepositoryTest` and `PromotionAndCartRepositoryTest` verifying Criteria SQL specifications, `@Version` optimistic locking, atomic `decrementStockIfAvailable` / `incrementStock` queries, `@EntityGraph` loading, and single-query deletes.
- **Integration, security & concurrency (`@SpringBootTest`):** `SecurityConfigTest`, `ApiExceptionHandlerTest`, `ProductionDefaultsTest`, `WebMvcFlowIntegrationTest`, controller tests, and `CheckoutFacadeIntegrationTest` (including multithreaded stock decrement races, concurrent `CANCEL`/`CANCEL` and `CANCEL`/`SHIP` transitions, and post-commit rollback checks).

## Ideas for Future Work

If the project is extended beyond the course scope, natural next steps would be:
- **Outbox + Kafka:** Transactional Outbox with Apache Kafka (`orders`, `inventory`, `audit` topics), idempotent consumers, and Dead Letter Topics.
- **JWT + SPA frontend:** Moving to `/api/v1/**` with OAuth2 Resource Server JWT + rotating refresh tokens (or Keycloak PKCE) and a separate React/Vue/Angular client.
- **Resiliency & payments:** Bucket4j + Redis rate limiting, Resilience4j circuit breakers/retries, `Idempotency-Key` checkout protection, Stripe PaymentIntents webhooks, and live FX rates.
- **Production deployment:** Distroless Jib image, Nginx TLS reverse proxy, managed PostgreSQL, Actuator + Prometheus/Grafana/OpenTelemetry, and Testcontainers in CI/CD.
