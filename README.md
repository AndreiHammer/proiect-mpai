# Online Store with Configurable Promotions (`proiect-mpai`)

An enterprise Java 25 / Spring Boot 4.2.0 web application implementing an online store with a composable, database-driven promotion engine, per-user shopping carts, transactional checkout, order lifecycle management, and role-based access control.

Built as a Master's project for the **Modele de proiectare a aplicațiilor de întreprindere** (MPAI, 2026–2027) course — **Topic 3 (*Magazin online cu promoții configurabile*)**, fulfilling all course requirements:
- **Java 25** (≥ Java 17) with Virtual Threads enabled
- **4-layer package architecture** (`model`, `repository`, `service`, `presentation`)
- **Dual DBMS support** via Spring profiles: **H2** (in-memory, `MODE=PostgreSQL`) and **PostgreSQL 17**
- **Declarative Liquibase migrations (`001`–`009`)** with startup seed data (catalog, promotions, users, and demo orders)
- **7 distinct design patterns** (1 mandatory **Specification** + 6 creational, structural, and behavioral patterns)

---

## Key Features

- **Catalog & Composable Filtering:** Database-level filtering by category, price range, keyword, and stock availability via Spring Data JPA `Specification<Product>`, paginated (`default-page-size: 12`, `max-page-size: 100`), with consumer-safe stock pills (`In Stock` / `Low Stock` / `Out of Stock`) hiding exact inventory counts from non-admin users.
- **Configurable Promotion Engine:** Supports `PERCENTAGE`, `BUY_TWO_GET_ONE` (2+1 free), and `THRESHOLD` promotions, with optional target `ProductCategory`, minimum order threshold, priority ordering, active toggle, and `isBundlePromotion` stacking vs. exclusive priority-first behavior.
- **Money Value Object & Precision:** `@Embeddable` `Money` (`BigDecimal` scaled to 2 with `RoundingMode.HALF_UP` + `CurrencyCode` `RON`/`EUR`) across entities, specifications, services, and `MoneyDto` JSON payloads (`{"amount": "100.00", "currency": "RON"}`).
- **Per-User Carts & Transactional Checkout:** Isolated per-customer carts, live stacked discount breakdown, optional immediate payment (`payNow`), `Clock`-backed 12-character order numbers (`ORD-YYYYMMDD-XXXXXXXXXXXX`), `productId`-sorted atomic conditional stock decrements, and atomic stock restoration on `CANCEL`.
- **Role-Based Access Control (Spring Security):** Separate `CUSTOMER` and `ADMIN` roles across 3 `SecurityFilterChain`s:
  - `@Order(1)` H2 Console (active only on the `h2` profile)
  - `@Order(2)` Stateless `/api/**` (HTTP Basic, `SessionCreationPolicy.STATELESS`, RFC 7807 `ProblemDetail` JSON `401`/`403` & error handling)
  - `@Order(3)` Stateful MVC `formLogin` (full CSRF protection, hardened `HttpOnly`/`SameSite=Lax` session cookies, role-aware login redirects)
- **Unified Admin Workspace:** 5-tab navigation (`Products | Promotions | Orders | Carts | Audit Log`) for managing catalog inventory, configuring promotions, inspecting customer carts, managing orders, and reviewing audit/low-stock logs.
- **Post-Commit Audit & Alerts:** Domain events published via `ApplicationEventPublisher` and processed in `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` with `REQUIRES_NEW` transactions.
- **Concurrency & Pagination Hardening:** `@Version` optimistic locking on `Product` and `CustomerOrder`, 2-step ID-page + `@EntityGraph` order pagination (avoiding Hibernate `HHH90003004`), and `DuplicateResourceException` → `409 Conflict` translation for TOCTOU uniqueness races.

---

## Tech Stack

| Layer / Area | Technology |
|---|---|
| **Language & Runtime** | Java 25, Spring Boot `4.2.0` (Virtual Threads, `open-in-view: false`, `ddl-auto: validate`) |
| **Web & Templating** | Spring MVC, Thymeleaf, `thymeleaf-extras-springsecurity6`, Bean Validation |
| **API Documentation** | `springdoc-openapi` `3.3.0` (OpenAPI 3 + Swagger UI) |
| **Security** | Spring Security (`BCryptPasswordEncoder`, 3 `SecurityFilterChain`s) |
| **Data & Migrations** | Spring Data JPA (Hibernate), Liquibase (`001`–`009` declarative YAML changelogs) |
| **Databases** | PostgreSQL 17 (`postgres` profile), H2 in-memory `MODE=PostgreSQL` (`h2` / `test` profile, `developmentOnly`) |
| **Build & Containers** | Gradle (`9.9.3` wrapper), Lombok, Google Jib `3.5.5`, Docker Compose |
| **Testing** | JUnit 5, Mockito, Spring Boot Test (`@DataJpaTest`, `@SpringBootTest`, `MockMvc`, Security Test) |

---

## Architecture & Package Structure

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

---

## Design Patterns (7 Distinct Patterns)

| # | Pattern | Category | Package / Classes | Role in the Application |
|---|---|---|---|---|
| 1 | **Specification** | **Mandatory** | `model.specification.ProductSpecification`, `PromotionSpecification` | Composable DB-level Criteria predicates (`and`/`or`/`not`) for catalog filtering and promotion eligibility via `JpaSpecificationExecutor`. |
| 2 | **Builder** | Creational | `model.entity.*`, `model.dto.*`, `service.MpaiShopMapper` | Fluent construction of domain entities, DTOs, and Entity ↔ DTO mappings via Lombok `@Builder`. |
| 3 | **Factory Method** | Creational | `service.promotion.factory.*` (`PromotionDecoratorFactory`, 3 concrete factories, `PromotionFactoryProvider`) | Instantiates the matching promotion decorator for each `Promotion` entity type (`EnumMap` registry). |
| 4 | **Decorator** | Structural | `service.promotion.*` (`CartPricing`, `BaseCartPricing`, `PromotionDecorator`, 3 concrete decorators) | Dynamically wraps base cart pricing to stack multiple active promotions and build an itemized discount breakdown. |
| 5 | **Facade** | Structural | `service.CheckoutFacade` | Orchestrates checkout behind a single transactional entry point (validation → pricing → atomic stock decrement → order save → cart clear → event publication → optional `payNow`). |
| 6 | **State** | Behavioral | `service.state.*` (`OrderState`, 5 concrete states, `OrderStateResolver`) | Governs order lifecycle transitions (`NEW`, `PAID`, `SHIPPED`, `DELIVERED`, `CANCELLED`), role-filtered `allowedActions`, and invalid-transition exceptions. |
| 7 | **Observer** | Behavioral | `service.observer.*` (`OrderObserver`, `OrderEventPublisher`, `AuditLogOrderObserver`, `LowStockAlertObserver`) | Publishes post-commit `OrderEvent`s to decoupled observers that persist `AuditEvent`s and `LOW_STOCK_ALERT`s (`stockQuantity <= 3`) in `REQUIRES_NEW` transactions. |

### Configurable Promotion Pipeline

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

**Concrete Stacking Example:**
- Cart: `3 × Clean Code` (`BOOKS`, `100.00 RON`) + `1 × Wireless ANC Headphones` (`ELECTRONICS`, `200.00 RON`) → **Subtotal: `500.00 RON`**
  1. `priority = 1` — **2+1 Free on Books** (`BuyTwoGetOneDecorator`): 1 free unit → **`-100.00 RON`** *(remaining: `400.00 RON`)*
  2. `priority = 2` — **15% Off Electronics** (`PercentageDiscountDecorator`): 15% of `200.00 RON` → **`-30.00 RON`** *(remaining: `370.00 RON`)*
  3. `priority = 3` — **50 RON Off Cart ≥ 300 RON** (`ThresholdDiscountDecorator`): `370.00 >= 300.00` → **`-50.00 RON`** *(remaining: `320.00 RON`)*
- **Result:** Total Discounts = **`-180.00 RON`**, Final Total = **`320.00 RON`**.

### Order Lifecycle State Machine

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

---

## How to Run

**Prerequisites:** Java 25, and Docker + Docker Compose (for PostgreSQL or containerized runs).

> [!NOTE]
> `src/main/resources/application.yml` intentionally omits `spring.profiles.default` so deployments fail fast if database configuration is missing. Always specify `--spring.profiles.active=h2` or `--spring.profiles.active=postgres`.

### Option 1: Local with H2 In-Memory (Fastest)

```powershell
.\gradlew.bat bootRun --args="--spring.profiles.active=h2"
```
*(On Linux/macOS, use `./gradlew bootRun --args="--spring.profiles.active=h2"`.)*

- **App URL:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html` (OpenAPI JSON at `http://localhost:8080/v3/api-docs`)
- **H2 Console:** `http://localhost:8080/h2-console` (`JDBC URL`: `jdbc:h2:mem:mpaidb`, User: `sa`, Password: empty)
- **Demo Account Hints:** Automatically shown on `/login` (`app.demo.enabled: true` in `application-h2.yml`).

### Option 2: Local App + PostgreSQL in Docker

1. Start only PostgreSQL 17 (`mpai_shop`, user `mpai`, password `mpai` on port `5432`):
   ```powershell
   docker compose -f docker/docker-compose.yml --profile postgres up -d postgres
   ```
2. Run the application locally with the `postgres` profile:
   ```powershell
   .\gradlew.bat bootRun --args="--spring.profiles.active=postgres"
   ```

### Option 3: Full Docker Compose Stack (Google Jib)

1. Build the local Docker image (`andreihammer/proiect-mpai:latest`):
   ```powershell
   .\gradlew.bat jibDockerBuild
   ```
2. Start the full PostgreSQL + App stack:
   ```powershell
   docker compose -f docker/docker-compose.yml --profile postgres up
   ```
   *(Optional: `docker/docker-compose.yml` also defines an `h2` profile `--profile h2 up`, though `com.h2database:h2` and `spring-boot-h2console` are scoped as `developmentOnly` in `build.gradle` to keep production Jib images H2-free, so **Option 1** is recommended for H2.)*

### Demo Accounts & Seed Data

Liquibase seeds 10 products across 4 categories (`BOOKS`, `ELECTRONICS`, `HOME`, `ACCESSORIES`), 5 configurable promotions, 3 demo orders, and 3 demo accounts:

| Username | Password | Role | Notes |
|---|---|---|---|
| `admin` | `admin` | `ADMIN` | Redirects to `/admin/products` on login |
| `andreiciocan` | `andreiciocan` | `CUSTOMER` | Seeded with demo orders (`ORD-DEMO-0001`, `ORD-DEMO-0003`) |
| `mateiciobanu` | `mateiciobanu` | `CUSTOMER` | Seeded with demo order (`ORD-DEMO-0002`) |

---

## Web UI & REST API Quick Reference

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

Interactive API documentation is available at `/swagger-ui.html` (OpenAPI 3 spec at `/v3/api-docs`) — click **Authorize** and sign in with HTTP Basic credentials (e.g. `admin`/`admin` or `andreiciocan`/`andreiciocan`).

All `/api/**` endpoints use **stateless HTTP Basic Auth** (`SessionCreationPolicy.STATELESS`), return paginated `PageResponseDto<T>` (`?page=0&size=12`, max `100`), serialize money as `MoneyDto` (`{"amount": "100.00", "currency": "RON"}`), and return **RFC 7807 `ProblemDetail`** (`application/problem+json`) errors for `400`/`401`/`403`/`404`/`409`/`500`.

| Endpoint Group | Endpoints | Access |
|---|---|---|
| **Products** | `GET /products`, `GET /products/{id}`, `GET /products/filter` | Public |
| **Promotions** | `GET /promotions`, `GET /promotions/active` | Public |
| **Cart** | `GET /cart`, `GET /cart/count`, `POST /cart/items`, `PUT /cart/items/{cartItemId}`, `DELETE /cart/items/{cartItemId}`, `DELETE /cart`, `POST /cart/checkout` | `CUSTOMER` |
| **Orders** | `GET /orders`, `GET /orders/{orderId}`, `GET /orders/{orderNumber}/by-number`, `POST /orders/{orderId}/actions/{action}`, `GET /orders/customer/{orderId}/audit` | `CUSTOMER` / `ADMIN` |
| **Order Audit (All)** | `GET /orders/{orderId}/audit`, `GET /orders/audit` | `ADMIN` |
| **Admin** | `GET/POST /admin/products`, `GET/PUT/DELETE /admin/products/{id}`, `GET/POST /admin/promotions`, `GET/PUT/DELETE /admin/promotions/{id}`, `PATCH /admin/promotions/{id}/toggle`, `GET /admin/audit`, `GET /admin/carts` | `ADMIN` |

---

## Testing

Run the full automated test suite (uses `src/test/resources/application.yml` with the `h2` profile):

```powershell
.\gradlew.bat test
```

The suite contains **27 test classes** covering:
- **Unit Tests:** All 7 design patterns (`SpecificationTest`, `BuilderMappingTest`, `PromotionDecoratorAndFactoryTest`, `OrderStateTest`, `OrderObserverTest`), `MoneyTest`, `FormValidationTest`, `PageResponseDtoTest`, and `PaginationUtilsTest`.
- **Repository Slices (`@DataJpaTest`):** `ProductRepositoryTest`, `PromotionAndCartRepositoryTest` (Criteria SQL specs, `@Version` optimistic locking, atomic `decrementStockIfAvailable`/`incrementStock`, `@EntityGraph`, single-query deletes).
- **Integration, Security & Concurrency (`@SpringBootTest`):** `ProiectMpaiApplicationTests`, `ProductionDefaultsTest`, `SecurityConfigTest`, `ApiExceptionHandlerTest`, `CheckoutFacadeIntegrationTest` (including multithreaded stock decrement and concurrent `CANCEL`/`CANCEL` & `CANCEL`/`SHIP` races + post-commit rollback checks), `CatalogControllerTest`, `CartControllerTest`, `OrderControllerTest`, `AdminControllerTest`, `AuthControllerTest`, and `WebMvcFlowIntegrationTest`.

---

## Future Extensions

All high-priority security, concurrency, and pagination improvements from the project audit have been completed. Planned enterprise extensions for future iterations include:

- **Event-Driven Architecture:** Transactional Outbox + **Apache Kafka** (`orders`, `inventory`, `audit` topics) with idempotent consumers and Dead Letter Topics.
- **Decoupled SPA Frontend & JWT:** `/api/v1/**`, OAuth2 Resource Server JWT + rotating refresh tokens (or Keycloak PKCE), and a React/Vue/Angular SPA.
- **Resiliency & Real Payments:** **Bucket4j + Redis** distributed rate limiting, **Resilience4j** circuit breakers/retries, `Idempotency-Key` checkout protection, **Stripe PaymentIntents** webhooks, and live multi-currency FX rates.
- **Cloud Production Deployment:** Distroless Jib image, Nginx TLS reverse proxy, managed Cloud PostgreSQL, Spring Boot Actuator + Prometheus/Grafana/OpenTelemetry, and Testcontainers CI/CD.
