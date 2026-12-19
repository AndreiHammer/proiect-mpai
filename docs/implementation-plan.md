# Implementation Plan — Online Store with Configurable Promotions (MPAI)

## 1. Project Scope & Goals

Build an enterprise Java 25 / Spring Boot 4.2.0 MVC + Thymeleaf application for **Topic 3 — Online Store with Configurable Promotions**, structured across the 4 required layers (`model`, `repository`, `service`, `presentation`), backed by JPA + Liquibase, two Spring profiles (`h2` in-memory and `postgres` in Docker), initial seed data on startup, and containerization via **Google Jib** + **Docker Compose**.

### Architecture & Workflow Decisions
- **Team size:** 2 members ⇒ minimum **6 distinct design patterns** (`1 mandatory + 3 from C3–C5 + 2`). This plan implements **7 distinct patterns** (providing a safety margin and balanced coverage across creational, structural, and behavioral patterns).
- **No Spring Security (Phases 1–7) & Planned Extensions (Phases 6–10):**
  - Phases 1–7 use simple Client / Admin navigation in the Thymeleaf UI for fast testing during presentation.
  - **Phase 6** replaces raw `BigDecimal` monetary fields with a dedicated `@Embeddable` `Money` value object (`BigDecimal amount` + `CurrencyCode currency`, single store currency `RON` for now, extensible to multi-currency) across all layers (DB, entities, DTOs, specifications, services/patterns, REST API, Thymeleaf UI).
  - **Phase 7** hardens database performance and concurrency safety (eliminating remaining N+1 / redundant queries, adding Liquibase secondary indexes, adding `@Version` optimistic locking on `Product` with `409 Conflict` handling, and switching checkout stock decrements to deadlock-safe atomic conditional `UPDATE`s).
  - **Phase 8** adds Spring Security and multi-user isolation (role-based access control + per-user carts & orders) with pure Spring MVC + Thymeleaf (no separate frontend needed).
  - **Phase 9** hardens security, REST API error contracts, concurrency, and production defaults (splitting stateless `/api/**` and stateful MVC `SecurityFilterChain`s + session cookie flags, moving REST controllers into `presentation.rest` with RFC 7807 `ProblemDetail` `ApiExceptionHandler`, adding `CustomerOrder.@Version` + `productId`-sorted atomic `incrementStock`, decoupling observers to `@TransactionalEventListener(AFTER_COMMIT)` + `REQUIRES_NEW`, excluding H2/H2 Console from production builds + gating `/login` demo hints, adding `Clock`-backed 12-char `orderNumber`s + consistent username normalization + TOCTOU `DuplicateResourceException` `409 Conflict` handling, and eliminating Admin Cart N+1 & Consumer Cart duplicate promotion queries).
  - **Phase 10** adds end-to-end pagination across repositories, services, REST (`PageResponseDto<T>`), and MVC + Thymeleaf (`fragments/layout.html` pagination fragment), enforcing `default-page-size: 12` and `max-page-size: 100` (`PaginationUtils`), using a 2-step ID-page + `@EntityGraph(attributePaths = "items")` hydration pattern on `CustomerOrderRepository` (avoiding Hibernate `HHH90003004`), and removing unused unbounded `List` queries.
- **Lombok & Java Classes (no `record`):**
  - JPA entities (`model.entity`): all entities extend `BaseEntity` (`@MappedSuperclass` with Spring Data JPA Auditing via `audit.AuditAware`) and use `@Getter`, `@Setter`, `@Builder` *(with `@Builder.Default` on collections)*, `@NoArgsConstructor`, `@AllArgsConstructor`, `@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)` on `id`, and `@ToString` (excluding lazy relationships) — **never `@Data`** on entities.
  - DTOs & forms (`model.dto`, `model.form`): Java classes with `@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor` — no `record`.
  - Domain value objects (`model.valueobject`, e.g. `Money`): immutable/encapsulated Java classes (no `record`) with `@Embeddable`, Lombok getters, value-based `equals`/`hashCode`, `Comparable<Money>`, currency-safe arithmetic (`add`, `subtract`, `multiply`, `percentage`, `max`, `min`, `isZero`, `isPositive`, `isNegative`, `isZeroOrNegative`, `isGreaterThanOrEqualTo`), and explicit `RoundingMode.HALF_UP` (scale 2).
- **Liquibase & Constraints:**
  - `001-create-schema.yaml` is kept purely declarative YAML (no raw `- sql:` blocks), with `BaseEntity` audit columns (`created_at`, `created_by`, `updated_at`, `updated_by`) defined on all 6 tables.
  - Domain value validation (e.g., non-negative price/stock) is enforced via Bean Validation (`@DecimalMin`, `@Min`, `@NotBlank`, etc.) on DTOs/forms.
- **Incremental Vertical-Slice Workflow (Human-in-the-loop):**
  - Instead of creating every entity, enum, and DTO upfront, each functional flow (Catalog, Cart & Promotions, Checkout & Orders, Admin) is implemented end-to-end as a vertical slice: only the entities, enums, DTOs, mapper methods, repositories, design patterns, services, controllers (`presentation.controller`, plus lightweight REST endpoints in `presentation.rest` for API/Postman testing), UI views, and tests needed for that slice are built and verified before moving on.
- **Spring Data JPA `Specification<T>` for Catalog & Promotion Filtering:**
  - Both catalog filtering (`model.specification.ProductSpecification` + `JpaSpecificationExecutor<Product>` on `ProductRepository`) and promotion eligibility filtering (`model.specification.PromotionSpecification` + `JpaSpecificationExecutor<Promotion>` on `PromotionRepository`) use **Spring Data JPA `Specification<T>`** instead of custom in-memory `Specification_DP<T>` stream filters.
  - **Rationale:** Pushes predicate evaluation and sorting (`WHERE ... ORDER BY ... ASC`) directly to the database via JPA Criteria SQL queries rather than loading entire tables into memory and filtering in Java streams — improving performance and scalability while still preserving the Specification design pattern (`and`, `or`, `not`, `unrestricted`) and providing production-ready `Sort`/`Pageable` support.

---

## 2. The 7 Distinct Design Patterns

| # | Pattern | Category | Package / Location | Concrete Role in the Application |
|---|---|---|---|---|
| 1 | **Specification** | **Mandatory** | `model.specification` (`ProductSpecification` & `PromotionSpecification` via Spring Data JPA `Specification<T>` + `JpaSpecificationExecutor`) | Composable DB-level catalog filtering (`and`/`or`/`not`: category, price range, keyword, in-stock) + DB-level promotion eligibility filtering (`isActive`, `appliesToCategories`, `eligibleForSubtotal`) |
| 2 | **Builder** | Creational | `model.entity`, `model.dto`, `service.MpaiShopMapper` | Fluent construction of complex objects (`Product`, `CustomerOrder`, `CartSummaryDto`, etc.) and Entity ↔ DTO mapping via Lombok `@Builder` |
| 3 | **Factory Method** | Creational | `service.promotion.factory` | Instantiating the concrete promotion decorator (`Percentage`, `BuyTwoGetOne`, `Threshold`) based on the `Promotion` entity stored in DB |
| 4 | **Decorator** | Structural | `service.promotion` | Combining / stacking multiple active promotions over base cart pricing (`BaseCartPricing`), producing a detailed discount breakdown |
| 5 | **Facade** | Structural | `service.CheckoutFacade` | Transactional orchestration of order placement (stock validation → promotion calculation → order creation → stock decrement → cart clearing → notifications) |
| 6 | **State** | Behavioral | `service.state` | Order lifecycle (`NEW` → `PAID` → `SHIPPED` → `DELIVERED` / `CANCELLED`), controlling valid transitions and available UI actions |
| 7 | **Observer** | Behavioral | `service.observer` | Publishing order events (`OrderEventPublisher`) to concrete observers (`AuditLogOrderObserver` — persists events to `audit_events` via `AuditEventRepository`, and `LowStockAlertObserver` — creates `LOW_STOCK_ALERT` when `stockQuantity <= 3`) |

---

## 3. Application Architecture & Package Structure (`com.csie.proiectmpai`)

```text
com.csie.proiectmpai
├── audit                          # JPA Auditing configuration
│   └── AuditAware.java            # [Done] Resolves authenticated username from SecurityContextHolder, fallback "MPAI_DB_AUDITOR"
├── config                         # [Done] Security & application configuration
│   ├── SecurityConfig.java        # [Done] 3 SecurityFilterChains (@Order(1) H2 console on h2 profile; @Order(2) stateless /api/** with SessionCreationPolicy.STATELESS, CSRF disabled, httpBasic, JSON 401/403 ProblemDetail; @Order(3) stateful MVC formLogin with role-aware redirect, logout, BCryptPasswordEncoder, full CSRF, CUSTOMER-only /cart/**, ADMIN-only /admin/**)
│   └── TimeConfig.java            # [Done] Provides @Bean Clock (systemDefaultZone) for deterministic orderNumber generation
├── exception                      # [Done] Shared domain exceptions
│   └── DuplicateResourceException.java # [Done] Domain conflict exception mapped to 409 Conflict (username/email/SKU/cart/orderNumber races)
├── model                          # Domain layer (Java classes + enums only, NO records)
│   ├── valueobject                # [Done] JPA @Embeddable domain value objects
│   │   └── Money.java             # [Done] @Embeddable (BigDecimal amount + CurrencyCode currencyCode), Comparable<Money>, currency mismatch checks, RoundingMode.HALF_UP scale 2, arithmetic & comparison helpers, zero(CurrencyCode) / zeroRon() / ofRon(BigDecimal)
│   ├── entity                     # JPA entities extending BaseEntity (NO @Data)
│   │   ├── BaseEntity.java        # [Done] @MappedSuperclass (createdAt, createdBy, updatedAt, updatedBy)
│   │   ├── Product.java           # [Done] @Embedded Money price, @Version optimistic locking
│   │   ├── Promotion.java         # [Done] BigDecimal discountPercentage + @Embedded Money discountAmount + @Embedded Money minOrderAmount
│   │   ├── CartItem.java          # [Done] ManyToOne User user + Product product, unique (user_id, product_id)
│   │   ├── CustomerOrder.java     # [Done] ManyToOne User user, @Embedded Money subtotal, totalDiscount, finalTotal, @Version optimistic locking
│   │   ├── OrderItem.java         # [Done] @Embedded Money unitPrice, lineTotal
│   │   ├── AuditEvent.java        # [Done]
│   │   └── User.java              # [Done] Extends BaseEntity (username, email, passwordHash, fullName, UserRole role, enabled)
│   ├── dto                        # DTOs (@Data @Builder @NoArgsConstructor @AllArgsConstructor)
│   │   ├── MoneyDto.java          # [Done] @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount + CurrencyCode currency -> {"amount": "100.00", "currency": "RON"}
│   │   ├── PageResponseDto.java   # [Done] Unified REST & MVC pagination wrapper (content, page, size, totalElements, totalPages, first, last, hasNext, hasPrevious) + static from(Page<T>)
│   │   ├── ProductDto.java, CatalogPageDto.java                                     # [Done] ProductDto.price -> MoneyDto; CatalogPageDto holds PageResponseDto<ProductDto>
│   │   ├── PromotionDto.java, CartItemDto.java, CartSummaryDto.java,                # [Done] monetary fields -> MoneyDto / Money
│   │   │   AppliedDiscountDto.java, PricingLineItem.java, PricingContext.java,
│   │   │   PricingBreakdown.java, AddToCartRequestDto.java, UpdateCartItemRequestDto.java
│   │   ├── OrderDto.java, OrderItemDto.java, AuditEventDto.java, OrderEvent.java    # [Done] OrderDto/OrderItemDto monetary fields -> MoneyDto
│   │   └── UserSummaryDto.java, UserCartDto.java                                    # [Done] Admin customer dropdown & per-customer cart summary DTOs
│   ├── form                       # Form objects (@Data @Builder @NoArgsConstructor @AllArgsConstructor)
│   │   ├── CatalogFilterForm.java, CheckoutForm.java, ProductForm.java,             # [Done] PromotionForm split into discountPercentage + discountAmount
│   │   │   PromotionForm.java
│   │   └── RegistrationForm.java                                                    # [Done] Bean Validation form for /register (with passwordsMatching)
│   ├── enumtype                   # Domain enums
│   │   ├── CurrencyCode.java      # [Done] RON (default store currency), EUR
│   │   ├── ProductCategory.java   # [Done] BOOKS, ELECTRONICS, HOME, ACCESSORIES
│   │   ├── PromotionType.java     # [Done] PERCENTAGE, BUY_TWO_GET_ONE, THRESHOLD
│   │   ├── OrderStatus.java, AuditEventType.java                                    # [Done]
│   │   ├── OrderAction.java       # [Done] Single source of truth for role-based permissions (Set<UserRole> allowedRoles + isAllowedFor)
│   │   └── UserRole.java          # [Done] CUSTOMER, ADMIN
│   └── specification              # [Mandatory] Spring Data JPA Specification<T> factory classes
│       ├── ProductSpecification.java                                                # [Done] queries embedded price.amount path
│       └── PromotionSpecification.java                                              # [Done] queries embedded minOrderAmount.amount + minOrderAmount.currencyCode
├── repository                     # Data access layer (Spring Data JPA)
│   ├── ProductRepository.java     # [Done] Extends JpaRepository + JpaSpecificationExecutor<Product>, findAllByOrderByNameAsc(Pageable), atomic decrementStockIfAvailable & incrementStock
│   ├── PromotionRepository.java   # [Done] Extends JpaRepository + JpaSpecificationExecutor<Promotion>, findAllByOrderByPriorityAsc(Pageable), findByActiveTrueOrderByPriorityAscIdAsc(/Pageable)
│   ├── CartItemRepository.java    # [Done] User-scoped queries (findByUserIdAndProductId, findWithProductByIdAndUserId, findAllByUserIdOrderByIdAsc, getTotalQuantityByUserId, deleteByIdAndUserIdReturningCount, deleteAllByUserId) + admin @EntityGraph findAllByUserIdInOrderByUserIdAscIdAsc
│   ├── CustomerOrderRepository.java # [Done] 2-step ID-page queries (findOrderIdsPage, findOrderIdsPageByUserId) + @EntityGraph(items) findWithItemsByIdIn, findWithItemsById(/AndUserId), findByOrderNumber(/AndUserId)
│   ├── AuditEventRepository.java  # [Done] Paginated audit queries + SQL-level eventType != LOW_STOCK_ALERT filtering
│   └── UserRepository.java        # [Done] findByUsername, findByUsernameIgnoreCase, existsByUsername, existsByUsernameIgnoreCase, existsByEmail, findAllByRoleOrderByFullNameAsc(UserRole, Pageable)
├── service                        # Business logic & design patterns
│   ├── MpaiShopMapper.java        # [Done] Money <-> MoneyDto mapping & updated entity/DTO/form mappers
│   ├── ProductService.java        # [Done] Paginated catalog listing & specification filtering (PaginationUtils), lookup, Admin CRUD & saveAndFlush/409 SKU race handling
│   ├── promotion                  # [Done - Structural] Decorator (CartPricing, BaseCartPricing, PromotionDecorator, 3 concrete decorators using Money)
│   │   └── factory                # [Done - Creational] Factory Method (PromotionDecoratorFactory + 3 concrete factories + PromotionFactoryProvider)
│   ├── PromotionService.java      # [Done] JPA Specification + preloaded in-memory calculatePricing overloads, paginated getAllPromotions/getActivePromotions, getActivePromotionEntities(), split Admin CRUD & SLF4J logging
│   ├── CartService.java           # [Done] User-scoped cart & ownership checks, getCartSummary(userId, preloadedPromotions), saveAndFlush/409 concurrent add handling + paginated admin getAllCustomerCarts(filterUserId, Pageable) with single promotion preload
│   ├── state                      # [Done - Behavioral] State (OrderState + 5 concrete states + OrderStateResolver + InvalidOrderStateTransitionException)
│   ├── observer                   # [Done - Behavioral] Observer (OrderObserver, OrderEventPublisher via ApplicationEventPublisher + @TransactionalEventListener(AFTER_COMMIT), AuditLogOrderObserver & LowStockAlertObserver in REQUIRES_NEW)
│   ├── CheckoutFacade.java        # [Done - Structural] Authenticated customer checkout, Money domain operations, atomic sorted stock decrement, Clock-backed 12-char orderNumber, saveAndFlush/409 handling, user-scoped cart clearing, immediate payNow transition & customer-filtered allowedActions
│   ├── OrderService.java          # [Done] 2-step paginated getAllOrders(..., Pageable), user ownership checks, optional admin filterUserId, role-based OrderAction.isAllowedFor(UserRole), saveAndFlush optimistic lock check & productId-sorted atomic incrementStock on CANCEL
│   ├── AuditService.java          # [Done] Paginated audit event queries (SQL-level customer filtering)
│   ├── CustomUserDetails.java     # [Done] UserDetails holding userId, username, email, fullName, role & authorities
│   ├── CustomUserDetailsService.java # [Done] Implements UserDetailsService with trimmed lowercase findByUsernameIgnoreCase lookup
│   └── UserService.java           # [Done] Customer registration (lowercase username/email, saveAndFlush + DuplicateResourceException 409) + BCryptPasswordEncoder + paginated getAllCustomers(Pageable) & dropdown-bounded getAllCustomers()
├── presentation                   # Presentation layer (Spring MVC + Thymeleaf + REST API)
│   ├── controller                 # MVC Thymeleaf controllers (scoped for GlobalModelAttributes & GlobalExceptionHandler)
│   │   ├── CatalogController.java # [Done] GET /, GET /catalog (@PageableDefault(size = 12), PageResponseDto<ProductDto>, active promotions; cart count via GlobalModelAttributes)
│   │   ├── CartController.java    # [Done] CUSTOMER-only @AuthenticationPrincipal GET /cart (single active-promotion preload), POST /cart/add, /cart/update, /cart/remove, /cart/clear, /cart/checkout
│   │   ├── OrderController.java   # [Done] @AuthenticationPrincipal & role-based guards GET /orders (paginated + admin ?userId= filter), GET /orders/{id}, POST /orders/{id}/action
│   │   ├── AdminController.java   # [Done] ADMIN-only paginated GET /admin/products, /admin/promotions, /admin/audit, /admin/carts + POST CRUD (handles DuplicateResourceException)
│   │   └── AuthController.java    # [Done] GET/POST /login (gates demo hints via app.demo.enabled), /register (role-aware redirect, handles DuplicateResourceException)
│   ├── rest                       # REST controllers (sibling package; nested MoneyDto JSON {"amount": "100.00", "currency": "RON"}; @AuthenticationPrincipal + stateless Basic Auth)
│   │   ├── ProductRestController.java   # [Done] /api/mpai/shop/products endpoints (public GET, paginated PageResponseDto<ProductDto>)
│   │   ├── CartRestController.java      # [Done] /api/mpai/shop/cart endpoints (CUSTOMER-only; GET, count, POST/PUT JSON, DELETE, POST checkout)
│   │   ├── PromotionRestController.java # [Done] /api/mpai/shop/promotions endpoints (public GET, paginated PageResponseDto<PromotionDto>)
│   │   ├── OrderRestController.java     # [Done] /api/mpai/shop/orders endpoints (paginated GET with optional ?userId= admin filter, paginated audit, actions)
│   │   └── AdminRestController.java     # [Done] /api/mpai/shop/admin endpoints (ADMIN-only; paginated products, promotions, audit, customer carts /carts)
│   └── advice                     # [Done] GlobalModelAttributes (0 for anonymous/ADMIN), GlobalExceptionHandler (MVC HTML 403/404/409/500), ApiExceptionHandler (@RestControllerAdvice for presentation.rest returning RFC 7807 ProblemDetail 400/403/404/409/500)
└── utils                          # Shared constants & formatting helpers
    ├── Constants.java             # [Done] embedded Money path constants, MODEL_PAGINATION & view/model constants
    ├── PaginationUtils.java       # [Done] DEFAULT_PAGE_SIZE=12, MAX_PAGE_SIZE=100, DROPDOWN_PAGE_SIZE=100, unsorted(), withSort(), dropdownLimit()
    └── ShopUtils.java             # [Done] Money conversion/scaling/trimming helpers
```

### Web UI (`src/main/resources`)
- `templates/fragments/layout.html` — **[Done]** shared head, role-aware navbar (`Catalog` for all; `Cart` + `Orders` for `CUSTOMER`; `Admin` for `ADMIN`; `Login`/`Register` vs. username + CSRF `Logout`), unified 5-tab `adminSubnav` (`Products` | `Promotions` | `Orders` | `Carts` | `Audit Log`), reusable `pagination(page, prevUrl, nextUrl)` fragment, flash alerts, footer.
- `templates/catalog.html` — **[Done]** composable filter form (`CatalogFilterForm`), active promotions banner (`View Cart & Discounts` hidden for `ADMIN`), paginated product grid (`MoneyDto` amount + currency) with filter-preserving pagination controls, consumer availability-only stock pills (`In Stock`, `Low Stock`, `Out of Stock` — exact quantities visible only to `ADMIN` in `/admin/products`), inline "Add to Cart" forms hidden for `ADMIN`.
- `static/css/styles.css` — **[Done]** clean, responsive, 100% offline stylesheet (including auth cards, navbar user/logout controls, admin customer carts layout, and `.pagination-bar`/`.pagination-controls` styles).
- `templates/cart.html` — **[Done]** interactive cart table (update/remove/clear), `MoneyDto` amount + currency display, live stacked `Decorator` promotion breakdown, and `CheckoutForm` pre-filled from `@AuthenticationPrincipal` (`POST /cart/checkout`, with `Pay later` / `Pay now` option).
- `templates/orders.html` & `templates/order-detail.html` — **[Done]** paginated order list (`MoneyDto` amount + currency) with `ADMIN` `adminSubnav`, customer filter dropdown (`?userId=`), and filter-preserving pagination controls, dynamic role-filtered `allowedActions` (`PAY`/`CANCEL` for `CUSTOMER`; `PAY`/`SHIP`/`DELIVER`/`CANCEL` for `ADMIN`), and customer-facing order status history (`LOW_STOCK_ALERT` filtered out).
- `templates/admin/products.html`, `admin/promotions.html`, `admin/carts.html`, `admin/audit.html` & `error.html` — **[Done]** paginated product management (`MoneyDto` display & exact stock counts), paginated configurable promotions (split `discountPercentage` / `discountAmount` inputs), paginated per-customer cart inspector (`admin/carts.html` showing all customers including empty carts with customer filter and `View Orders` link), paginated full Admin-only audit/low-stock event log, and friendly error page (supporting both `GlobalExceptionHandler` and Spring Security 403/404 attributes).
- `templates/login.html` & `templates/register.html` — **[Done]** Thymeleaf login and customer registration views with CSRF tokens, `?error`/`?logout` banners, inline validation feedback, and demo account hints gated by `app.demo.enabled`.

---

## 4. Configurable Promotions Flow (Phase 3 Target)

### A. Promotion Structure (`Promotion`)
Each promotion configured in DB / Admin contains:
- `name`, `description`
- `type` (`PromotionType`): `PERCENTAGE`, `BUY_TWO_GET_ONE`, `THRESHOLD`
- `targetCategory` (`ProductCategory`, optional — `null` applies to the entire cart)
- `discountPercentage` (`BigDecimal` — percentage e.g. `15.00` for `PERCENTAGE` promotions)
- `discountAmount` (`@Embedded Money` — fixed amount e.g. `50.00 RON` for `THRESHOLD` promotions; unused for `BUY_TWO_GET_ONE`)
- `minOrderAmount` (`@Embedded Money`, optional — minimum cart threshold, e.g. `300.00 RON`)
- `priority` (`Integer` — evaluation and application order: `0`, `1`, `2`, `3`...)
- `isBundlePromotion` (`boolean` — `true` if stackable with other promotions, `false` if exclusive)
- `active` (`boolean` — instant enable/disable from Admin)

### B. Pattern Collaboration During Cart Pricing
```text
PricingContext (cart items, categories, initial subtotal)
        │
        ▼  1. Specification (Mandatory — Spring Data JPA)
PromotionRepository.findAll(spec, Sort.by("priority").ascending())
using PromotionSpecification: isActive AND appliesToCategories AND eligibleForSubtotal
        │
        ▼  2. Factory Method (Creational)
PromotionFactoryProvider → selects factory by PromotionType
and creates the concrete decorator
        │
        ▼  3. Decorator (Structural)
Successive wrapping over BaseCartPricing (respecting isBundlePromotion priority rule;
runtime checks: runningTotal >= minOrderAmount in Threshold, qty >= 3 in BuyTwoGetOne):
ThresholdDecorator( PercentageDecorator( BuyTwoGetOneDecorator( BaseCartPricing ) ) )
        │
        ▼
PricingBreakdown (subtotal, list of applied discounts, totalDiscount, finalTotal)
```

### C. Rule for `isBundlePromotion` (Priority-First Strategy)
- Eligible active promotions are traversed in ascending order of `priority`.
- Promotions with `isBundlePromotion = true` stack successively via `Decorator`, each computing its discount against the current running total and appending an `AppliedDiscountDto` entry to `PricingBreakdown` (clamped so total never drops below `0.00`).
- When an exclusive promotion (`isBundlePromotion = false`) is encountered:
  - If it is the **first eligible promotion** (no other promotions have been applied before it), **only it** is applied and the chain stops.
  - If bundle promotions have already been applied before it, the exclusive promotion is **skipped**.

### D. Concrete Numeric Example
Cart contents:
- 3 × *Clean Code* (`BOOKS`) × 100.00 RON = **300.00 RON**
- 1 × *Căști Wireless ANC* (`ELECTRONICS`) × 200.00 RON = **200.00 RON**
- **Subtotal (`BaseCartPricing`)**: **500.00 RON**

Active promotions (`isBundlePromotion = true`), evaluated by `priority`:
1. `priority = 1` — **2+1 Free on Books** (`BuyTwoGetOneDecorator`): 3 units of the same title ⇒ 1 free ⇒ **-100.00 RON** *(remaining total: 400.00 RON)*
2. `priority = 2` — **15% Off Electronics** (`PercentageDiscountDecorator`): 15% × 200.00 RON ⇒ **-30.00 RON** *(remaining total: 370.00 RON)*
3. `priority = 3` — **50 RON Off Cart >= 300 RON** (`ThresholdDiscountDecorator`): 370.00 ≥ 300.00 ⇒ **-50.00 RON** *(remaining total: 320.00 RON)*

Final result: **Total discounts = -180.00 RON**, **Final total = 320.00 RON**.

---

## 5. Infrastructure & Technical Setup (Current State)

- **`build.gradle`**: Spring Boot `4.2.0`, Java `25`, Gradle `9.9.3`, Google Jib plugin `3.5.5` (`jibDockerBuild { targetImage="andreihammer/${project.name}" }`), `spring-boot-starter-validation`, `spring-boot-starter-security`, `thymeleaf-extras-springsecurity6`, `spring-boot-starter-security-test`, `developmentOnly` `spring-boot-h2console` + `com.h2database:h2` (+ `testRuntimeOnly 'com.h2database:h2'`, excluded from production `bootJar`/Jib images), Lombok, `com.fasterxml:classmate:1.8.0@jar`, PostgreSQL driver.
- **Spring Profiles**:
  - `src/main/resources/application.yml` — no default profile (fail-fast if profile/DB config is omitted in production), `open-in-view: false`, `hibernate.ddl-auto: validate`, virtual threads enabled, Liquibase enabled, `spring.data.web.pageable` (`default-page-size: 12`, `max-page-size: 100`), `app.demo.enabled: ${APP_DEMO_ENABLED:false}`, and hardened session cookie flags (`http-only: true`, `same-site: lax`, `secure: ${SESSION_COOKIE_SECURE:false}`).
  - `src/main/resources/application-h2.yml` — H2 in-memory with `MODE=PostgreSQL`, console at `/h2-console`, and `app.demo.enabled: true`.
  - `src/main/resources/application-postgres.yml` — PostgreSQL configurable via `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD`.
  - `src/test/resources/application.yml` — sets `spring.profiles.default: h2` for automated tests.
- **Liquibase** (purely declarative YAML):
  - `src/main/resources/db/changelog/db.changelog-master.yaml`
  - `src/main/resources/db/changelog/changes/001-create-schema.yaml` — all 6 tables (`products`, `promotions`, `cart_items`, `customer_orders`, `order_items`, `audit_events`) aligned with `BaseEntity` audit columns (`created_at`, `created_by`, `updated_at`, `updated_by`).
  - `src/main/resources/db/changelog/changes/002-seed-catalog-and-promotions.yaml` — 10 products across 4 categories (`BOOKS`, `ELECTRONICS`, `HOME`, `ACCESSORIES`), 5 promotions (4 with `is_bundle_promotion = true`, 1 exclusive with `is_bundle_promotion = false`), and 1 initial `audit_events` row (`SYSTEM_INIT`).
  - `src/main/resources/db/changelog/changes/003-seed-demo-orders.yaml` — **[Phase 4]** declarative Liquibase seed for demo orders, order items, and audit events (no `DemoOrderSeeder` Java class).
  - `src/main/resources/db/changelog/changes/004-add-monetary-amount-columns.yaml` — **[Phase 6]** declarative Liquibase migration adding currency columns across `products`, `promotions`, `customer_orders`, and `order_items`, and splitting `promotions.discount_value` into `discount_percentage` + `discount_amount`/`discount_currency`.
  - `src/main/resources/db/changelog/changes/005-add-indexes.yaml` — **[Phase 7]** declarative Liquibase migration adding secondary indexes on `order_items(order_id, product_id)`, `customer_orders(created_at DESC)`, `audit_events(created_at DESC, id DESC / order_number / event_type)`, `promotions(active, priority)`, and `products(category, price)`.
  - `src/main/resources/db/changelog/changes/006-add-product-version.yaml` — **[Phase 7]** declarative Liquibase migration adding `version` (`BIGINT`, default `0`, `NOT NULL`) to `products` for JPA `@Version` optimistic locking.
  - `src/main/resources/db/changelog/changes/007-add-users-and-roles.yaml` — **[Phase 8]** declarative Liquibase migration creating `users` table (`UserRole` `CUSTOMER`/`ADMIN`), replacing `cart_items` single-product uniqueness with `user_id` FK + composite unique `(user_id, product_id)`, and adding `customer_orders.user_id` FK + `(user_id, created_at DESC)` index.
  - `src/main/resources/db/changelog/changes/008-seed-users-and-backfill-orders.yaml` — **[Phase 8]** declarative Liquibase seed inserting 3 BCrypt-hashed demo accounts (`admin`, `andreiciocan`, `mateiciobanu`), backfilling demo & any legacy `WHERE user_id IS NULL` orders, and enforcing `NOT NULL` on `customer_orders.user_id`.
  - `src/main/resources/db/changelog/changes/009-add-customer-order-version.yaml` — **[Phase 9]** declarative Liquibase migration adding `version` (`BIGINT`, default `0`, `NOT NULL`) to `customer_orders` for JPA `@Version` optimistic locking.
- **Docker Compose (`docker/docker-compose.yml`)**: `postgres` and `h2` profiles:
  - Build local image: `.\gradlew.bat jibDockerBuild`
  - PostgreSQL only in Docker (for running app from IDE with `postgres` profile): `docker compose -f docker/docker-compose.yml --profile postgres up -d postgres`
  - Full Postgres stack: `docker compose -f docker/docker-compose.yml --profile postgres up`
  - H2 stack: `docker compose -f docker/docker-compose.yml --profile h2 up`

---

## 6. Implementation Phases (10 Planned Phases — 5 Core Vertical Slices + Phase 6 Monetary Refactoring + Phase 7 DB & Concurrency Optimizations + Phase 8 Multi-User RBAC + Phase 9 Security, REST API & Concurrency Hardening + Phase 10 End-to-End Pagination)

- [x] **Phase 1 — Infrastructure, Spring Profiles (H2 / PostgreSQL), Liquibase & Docker Compose** *(Completed)*
- [x] **Phase 2 — Vertical Slice 1: Catalog Flow (`Specification` + `Builder`, without Admin)** *(Completed)*
  - `BaseEntity`, `AuditAware`, `Product`, `ProductCategory` (`BOOKS`, `ELECTRONICS`, `HOME`, `ACCESSORIES`), Liquibase schema aligned with `BaseEntity` audit columns.
  - `ProductDto`, `CatalogFilterForm`, `MpaiShopMapper` (`Builder`), `ProductRepository` (with `JpaSpecificationExecutor<Product>`), `model.specification.ProductSpecification` (Spring Data JPA `Specification<Product>` factory methods), `ProductService` (with SLF4J transaction & filter logging).
  - `CatalogController` (`GET /`, `GET /catalog`), `ProductRestController` (`/api/mpai/shop/products/**`), `fragments/layout.html`, `catalog.html`, `styles.css`.
  - Tests: `SpecificationTest` (isolated `@DataJpaTest` verifying SQL Criteria predicates), `BuilderMappingTest`, `ProductRepositoryTest` (isolated `@DataJpaTest`), `ProductServiceTest`, `CatalogControllerTest`, `ProiectMpaiApplicationTests`.
- [x] **Phase 3 — Vertical Slice 2: Cart & Configurable Promotions Engine (`Specification` + `Factory Method` + `Decorator`)** *(Completed)*
  - Entities & enum: `Promotion`, `CartItem`, `PromotionType`.
  - DTOs & mapper methods: `PromotionDto`, `CartItemDto`, `CartSummaryDto`, `AppliedDiscountDto`, `PricingLineItem`, `PricingContext`, `PricingBreakdown`, `AddToCartRequestDto`, `UpdateCartItemRequestDto` + `MpaiShopMapper` additions (`toCartItemDto`, `toPricingLineItem`, `toPromotionDto`).
  - Repositories: `PromotionRepository` (with `JpaSpecificationExecutor<Promotion>`), `CartItemRepository` (with `@EntityGraph` and `getTotalQuantity`).
  - Patterns & services: `model.specification.PromotionSpecification` (Spring Data JPA `Specification<Promotion>`), `service.promotion.factory` (`Factory Method`), `service.promotion` (`Decorator` with `isBundlePromotion` priority rule), `PromotionService`, `CartService` (both with SLF4J logging).
  - Presentation & UI: `CartController` (`/cart`, `/cart/add`, `/cart/update`, `/cart/remove`, `/cart/clear`), `CartRestController` (`/api/mpai/shop/cart/**`), `PromotionRestController` (`/api/mpai/shop/promotions/**`), `cart.html` with live discount breakdown, "Add to Cart" & active promotion badges on `catalog.html`, navbar cart badge & flash alerts.
  - Tests: `SpecificationTest` (promotion JPA specs), `BuilderMappingTest` (cart & promotion mapping), `PromotionDecoratorAndFactoryTest`, `PromotionAndCartRepositoryTest`, `CartServiceTest`, `CartControllerTest` (MVC + REST).
- [x] **Phase 4 — Vertical Slice 3: Checkout, Orders & Audit (`Facade` + `State` + `Observer`)** *(Completed)*
  - Entities & enums: `CustomerOrder`, `OrderItem`, `AuditEvent`, `OrderStatus`, `OrderAction`, `AuditEventType`.
  - DTOs & mapper methods: `OrderDto`, `OrderItemDto`, `AuditEventDto`, `CheckoutForm`, `OrderEvent` + `MpaiShopMapper` additions (`toOrderItem`, `toOrderItemDto`, `toOrderDto`, `toAuditEventDto`).
  - Repositories: `CustomerOrderRepository`, `AuditEventRepository`.
  - Patterns & services: `service.state` (`OrderState` + 5 concrete states + `OrderStateResolver` + `InvalidOrderStateTransitionException`), `service.observer` (`OrderObserver`, `OrderEventPublisher`, `AuditLogOrderObserver`, `LowStockAlertObserver`), `CheckoutFacade` (`Facade`), `OrderService` (including stock restoration on `CANCEL`), `AuditService`.
  - Seed data: `003-seed-demo-orders.yaml` Liquibase changelog (no `DemoOrderSeeder` class).
  - Presentation & UI: `OrderController` (`/orders`, `/orders/{id}`, `/orders/{id}/action`), `CartController` `POST /cart/checkout`, `OrderRestController` (`/api/mpai/shop/orders/**`), `CartRestController` `POST /api/mpai/shop/cart/checkout`, `orders.html`, `order-detail.html`, checkout form in `cart.html`, `Orders` navbar link.
  - Tests: `OrderStateTest`, `OrderObserverTest`, `OrderAndAuditServiceTest`, `BuilderMappingTest` (order & audit mapping), `CheckoutFacadeIntegrationTest`, `OrderControllerTest` (MVC + REST), `ProiectMpaiApplicationTests` (demo order seed counts).
- [x] **Phase 5 — Vertical Slice 4: Admin Panel, Exception Handling & Final Polish** *(Completed)*
  - Forms & validation: `ProductForm`, `PromotionForm` (Bean Validation annotations including `@DecimalMin`, `@Min`, `@NotBlank`, plus cross-field `@AssertTrue` checks).
  - Services & presentation: Admin CRUD methods in `ProductService` & `PromotionService`, `ShopUtils` (`trimOrNull`, `scaleMoney`), `AdminController` (`/admin/products`, `/admin/promotions`, `/admin/audit`), `AdminRestController` (`/api/mpai/shop/admin/**`), `GlobalModelAttributes`, `GlobalExceptionHandler`.
  - Audit visibility split: `AuditService.getCustomerEventsForOrder(...)` keeps customer-facing order status history (`ORDER_CREATED`, `ORDER_STATUS_CHANGED`, `ORDER_CANCELLED`) on `order-detail.html` while filtering out internal `LOW_STOCK_ALERT` events; `/admin/audit` (`admin/audit.html`) exposes the full filterable audit log (including `LOW_STOCK_ALERT` and `SYSTEM_INIT`).
  - UI & verification: `admin/products.html`, `admin/promotions.html`, `admin/audit.html`, `error.html`, `styles.css` polish, `FormValidationTest`, `ProductServiceTest` (Admin CRUD), `PromotionServiceAdminTest`, `BuilderMappingTest`, `AdminControllerTest`, `WebMvcFlowIntegrationTest`, full `.\gradlew.bat clean test`, and manual UI/API verification.
- [x] **Phase 6 — Monetary Amount Value Object (`Money` + `CurrencyCode` Across All Layers)** *(Completed)*
  - **Value Object & Enum (`model.valueobject`, `model.enumtype`):** `CurrencyCode` enum (`RON`, `EUR`) and `@Embeddable` `Money` Java class (`BigDecimal amount` with scale 2 / `RoundingMode.HALF_UP`, `CurrencyCode currencyCode`), `Comparable<Money>`, currency-safe arithmetic (`add`, `subtract`, `multiply(int)`, `percentage(BigDecimal)`, `min`, `max`, `isZero`, `isPositive`, `isNegative`, `isZeroOrNegative`, `isGreaterThanOrEqualTo`), value-based `equals`/`hashCode`, and `IllegalArgumentException` on mismatched currencies or null arguments.
  - **Database Schema (Liquibase `004-add-monetary-amount-columns.yaml`):** Purely declarative YAML migration adding `currency` columns (`price_currency`, `discount_currency`, `min_order_currency`, `subtotal_currency`, `total_discount_currency`, `final_total_currency`, `unit_price_currency`, `line_total_currency`), splitting `promotions.discount_value` into `discount_percentage` and `discount_amount` + `discount_currency`, backfilling existing rows, and dropping `discount_value`.
  - **JPA Entities & Specifications (`model.entity`, `model.specification`):** `@Embedded` `Money` (using `@AttributeOverrides`) on `Product` (`price`), `Promotion` (`discountAmount`, `minOrderAmount`, keeping `BigDecimal discountPercentage`), `CustomerOrder` (`subtotal`, `totalDiscount`, `finalTotal`), and `OrderItem` (`unitPrice`, `lineTotal`); updated `ProductSpecification.hasPriceBetween(...)` and `PromotionSpecification.eligibleForSubtotal(...)` to traverse embedded `amount` and `currencyCode` paths.
  - **DTOs, Forms & Mapper (`model.dto`, `model.form`, `service.MpaiShopMapper`):** Added `MoneyDto` (`@JsonFormat(shape = JsonFormat.Shape.STRING)`), updated `ProductDto`, `PromotionDto`, `CartItemDto`, `CartSummaryDto`, `AppliedDiscountDto`, `PricingLineItem`, `PricingContext`, `PricingBreakdown`, `OrderDto`, and `OrderItemDto`, extracted all form classes (`CatalogFilterForm`, `CheckoutForm`, `ProductForm`, `PromotionForm`) into `model.form`, split `PromotionForm` into `discountPercentage` + `discountAmount` with cross-field Bean Validation, and updated `MpaiShopMapper` + `ShopUtils`.
  - **Services & Design Patterns (`service`, `service.promotion`, `service.promotion.factory`):** Refactored `BaseCartPricing`, `PromotionDecorator`, `PercentageDiscountDecorator`, `BuyTwoGetOneDecorator`, `ThresholdDiscountDecorator`, `PromotionService`, `CartService`, `CheckoutFacade`, and `ProductService` to perform monetary arithmetic through `Money`.
  - **API & Presentation (`api`, `presentation`, Thymeleaf templates):** REST endpoints expose nested `MoneyDto` JSON (`{"amount": "100.00", "currency": "RON"}`) and accept split promotion fields; updated `catalog.html`, `cart.html`, `orders.html`, `order-detail.html`, `admin/products.html`, and `admin/promotions.html` to render `MoneyDto` amount + currency and separate percentage vs. fixed-amount inputs.
  - **Tests:** Added `MoneyTest` and updated `FormValidationTest`, `SpecificationTest`, `ProductRepositoryTest`, `PromotionAndCartRepositoryTest`, `BuilderMappingTest`, `PromotionDecoratorAndFactoryTest`, `CartServiceTest`, `CheckoutFacadeIntegrationTest`, `OrderAndAuditServiceTest`, `ProductServiceTest`, `PromotionServiceAdminTest`, `AdminControllerTest`, `CartControllerTest`, `OrderControllerTest`, and `WebMvcFlowIntegrationTest` (`.\gradlew.bat clean test` passing).
  - **Checkout Payment Option (Post-Phase 6 Enhancement):** Added `payNow` (`Boolean`, defaulting to `Boolean.FALSE` with null-safe `isPayNow()`) to `CheckoutForm`, immediate `NEW -> PAID` transition via `OrderStateResolver` + `OrderEventPublisher` in `CheckoutFacade.markOrderPaidAtCheckout(...)` (simulated payment; dedicated payment feature planned after Phase 8), tailored flash messaging in `CartController`, radio-card selector in `cart.html` / `styles.css`, and tests in `CheckoutFacadeIntegrationTest`, `OrderControllerTest` (MVC + REST), and `CartControllerTest`.
- [x] **Phase 7 — Database Query Optimization, Indexing & Concurrency Safety** *(Completed)*
  - **N+1 & Batch Query Fixes:** Batched product stock restoration in `OrderService.restoreStockOnCancelledOrder(...)` via `productRepository.findAllById(...)` + `productRepository.saveAll(...)` (eliminating `1 + N` `SELECT`s and `N` `save`s on order cancellation); added `@EntityGraph(attributePaths = "product") findWithProductById(Long)` in `CartItemRepository` for `CartService.updateQuantity(...)`; replaced `cartItemRepository.deleteAll()` with bulk `deleteAllInBatch()` in `CartService.clearCart()` and `CheckoutFacade.placeOrder(...)`.
  - **Query Cleanups:** Pushed customer audit event filtering (`eventType != LOW_STOCK_ALERT`) into SQL via `AuditEventRepository.findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc(...)`; replaced `existsById` + `deleteById` (3 queries) in `CartService.removeItem(...)` with a single `@Modifying` `CartItemRepository.deleteByIdReturningCount(Long)` query.
  - **Database Indexes (Liquibase `005-add-indexes.yaml`):** Added secondary indexes for `order_items(order_id)`, `order_items(product_id)`, `customer_orders(created_at DESC)`, `audit_events(created_at DESC, id DESC)`, `audit_events(order_number, created_at DESC, id DESC)`, `audit_events(event_type, created_at DESC, id DESC)`, `promotions(active, priority)`, and `products(category, price)`.
  - **Concurrency Safety (`@Version` + Atomic Stock `UPDATE`):** Added `products.version` via Liquibase `006-add-product-version.yaml`, `@Version` on `Product` (protecting admin edits and general updates), and `409 Conflict` handling for `ObjectOptimisticLockingFailureException` / `OptimisticLockException` in `GlobalExceptionHandler`. Switched `CheckoutFacade` stock decrements to a deadlock-safe (`productId`-sorted) atomic conditional `UPDATE` (`ProductRepository.decrementStockIfAvailable` with `flushAutomatically = true, clearAutomatically = true`) followed by `findAllById` so concurrent checkouts both succeed whenever stock is sufficient and cleanly throw `IllegalStateException("Insufficient stock...")` without `409` when stock runs out.
  - **Tests:** Added index/version assertions in `ProiectMpaiApplicationTests`, `@EntityGraph` / `deleteByIdReturningCount` / SQL audit filter tests in `PromotionAndCartRepositoryTest`, optimistic locking & atomic stock decrement tests in `ProductRepositoryTest`, and multithreaded concurrency + batch-cancel tests in `CheckoutFacadeIntegrationTest` (plus updated `OrderAndAuditServiceTest` and `CartServiceTest`).
- [x] **Phase 8 — Multi-User & Role-Based Access Control (Spring Security + Per-User Carts & Orders)** *(Completed)*
  - **Dependencies & Security Config:** Added `spring-boot-starter-security`, `thymeleaf-extras-springsecurity6`, and `spring-boot-starter-security-test` in `build.gradle`; added `SecurityConfig` with dual `SecurityFilterChain`s (`@Order(1)` `@Profile("h2")` for `/h2-console/**`, `@Order(2)` for main app: session-based form login with role-aware redirect — `ADMIN` to `/admin/products`, `CUSTOMER` to `/catalog` or saved request — logout, `BCryptPasswordEncoder`, CSRF on Thymeleaf forms, HTTP Basic + CSRF-ignored on `/api/mpai/shop/**`, public `/`, `/catalog`, `/login`, `/register`, `/css/**`, `/error`, `GET /api/mpai/shop/products/**`, `GET /api/mpai/shop/promotions/**`; `CUSTOMER`-only `/cart/**` & `/api/mpai/shop/cart/**`; `CUSTOMER`+`ADMIN` `/orders/**` & `/api/mpai/shop/orders/**`; `ADMIN`-only `/admin/**`, `/api/mpai/shop/admin/**`, and `/api/mpai/shop/orders/**/audit`).
  - **Database Schema & Entities (Liquibase migration):** `007-add-users-and-roles.yaml` creates `users` (`User` extending `BaseEntity` with `UserRole` `CUSTOMER`/`ADMIN`, unique `username`/`email`, `passwordHash`, `fullName`, `enabled`), adds `user_id` FK and composite unique `(user_id, product_id)` on `cart_items`, and adds `user_id` FK + index on `customer_orders`. `008-seed-users-and-backfill-orders.yaml` seeds 1 `ADMIN` (`admin`) and 2 `CUSTOMER` (`andreiciocan`, `mateiciobanu`) accounts with BCrypt hashes, backfills demo and any existing `WHERE user_id IS NULL` orders, and sets `customer_orders.user_id` `NOT NULL`. `AuditAware` resolves the authenticated username from `SecurityContextHolder` (falling back to `"MPAI_DB_AUDITOR"`).
  - **Repositories & Services:** Added `UserRepository`, `CustomUserDetails`, `CustomUserDetailsService`, and `UserService` (`registerCustomer` + `getAllCustomers`). Scoped `CartItemRepository` and `CustomerOrderRepository` by `user_id` (plus `@EntityGraph(attributePaths = {"user", "product"}) findAllByOrderByUserIdAscIdAsc` for N+1-free admin cart inspection). Updated `CartService`, `CheckoutFacade`, and `OrderService` for per-user isolation, `ADMIN` blocking from cart/checkout, admin `/orders?userId=` customer filtering, and admin `getAllCustomerCarts(filterUserId)` (showing all customers including empty carts).
  - **Role-Based Order Actions (`OrderAction` Single Source of Truth):** Moved allowed roles onto `OrderAction` (`Set<UserRole> allowedRoles` + `isAllowedFor(UserRole)`: `PAY`/`CANCEL` for `CUSTOMER` & `ADMIN`, `SHIP`/`DELIVER` for `ADMIN` only). `OrderService`, `CheckoutFacade`, and `OrderController` enforce and filter `allowedActions` via `OrderAction.isAllowedFor(...)`, throwing Spring Security `AccessDeniedException` (`403 Forbidden` in `GlobalExceptionHandler`) on unauthorized transitions.
  - **Presentation & UI (Pure Spring MVC + Thymeleaf):** Added `AuthController` (`/login`, `/register` with `RegistrationForm`), `login.html`, `register.html`, and `admin/carts.html` (`GET /admin/carts`, `GET /api/mpai/shop/admin/carts`). Updated `fragments/layout.html` with `sec:authorize` role-aware navbar (`Cart`/`Orders` for `CUSTOMER`, `Admin` for `ADMIN`) and a unified 5-tab `adminSubnav` (`Products | Promotions | Orders | Carts | Audit Log`) displayed across all admin pages as well as `/orders` and `/orders/{id}` for `ADMIN`. Updated `orders.html` with an `ADMIN`-only customer filter dropdown, `catalog.html` to hide exact stock counts (showing `In Stock` / `Low Stock` / `Out of Stock`) and hide cart/add-to-cart controls from `ADMIN`, and `error.html` to handle Spring Security 403/404 attributes.
  - **Tests:** Added `UserServiceAndAuthTest`, `SecurityConfigTest`, and `AuthControllerTest` (RBAC, `403` for `CUSTOMER` on `/admin/**`, `/admin/carts`, and `SHIP`/`DELIVER`, `403` for `ADMIN` on `/cart/**` and `/api/mpai/shop/cart/**`, `ADMIN` redirect to `/admin/products` on login, unified 5-tab `adminSubnav`, consumer stock pills hiding exact quantities, login/registration/CSRF flows) and multi-user isolation + admin customer filter tests in `PromotionAndCartRepositoryTest`, `CartServiceTest`, `OrderAndAuditServiceTest`, `CheckoutFacadeIntegrationTest`, `CartControllerTest`, `OrderControllerTest`, and `AdminControllerTest`.
- [x] **Phase 9 — Security, REST API & Concurrency Hardening** *(Completed)*
  - **Stateless API vs. Stateful MVC Security Split (`SecurityConfig`, `application.yml`):** Split `SecurityConfig` into 3 `SecurityFilterChain` beans: `@Order(1)` `@Profile("h2")` for `/h2-console/**`; `@Order(2)` stateless `/api/**` (`SessionCreationPolicy.STATELESS`, CSRF disabled on `/api/**` only, `httpBasic`, custom `AuthenticationEntryPoint` returning `401` JSON `ProblemDetail` + `WWW-Authenticate: Basic`, and `AccessDeniedHandler` returning `403` JSON `ProblemDetail`); and `@Order(3)` stateful MVC `formLogin` with full CSRF protection enabled. Hardened session cookies in `application.yml` (`http-only: true`, `same-site: lax`, `secure: ${SESSION_COOKIE_SECURE:false}`).
  - **REST Package Separation & RFC 7807 `ProblemDetail` (`presentation.rest`, `ApiExceptionHandler`):** Moved the 5 REST controllers out of `com.csie.proiectmpai.api` into `com.csie.proiectmpai.presentation.rest` (sibling to `presentation.controller` so MVC-scoped `@ControllerAdvice` beans do not overlap). Added `@RestControllerAdvice(basePackages = "com.csie.proiectmpai.presentation.rest")` `ApiExceptionHandler` returning RFC 7807 `ProblemDetail` (`application/problem+json`) payloads for `400` (validation field `errors` map, malformed JSON, type mismatch, missing parameter, `IllegalArgumentException`/`IllegalStateException`/`InvalidOrderStateTransitionException`), `403` (`AccessDeniedException`), `404` (`EntityNotFoundException`), `409` (`DuplicateResourceException`, `ObjectOptimisticLockingFailureException`, `DataIntegrityViolationException`), and `500` (without leaking internal exception messages).
  - **Order State-Transition Race & Atomic Stock Restoration (`CustomerOrder`, `OrderService`, `ProductRepository`, `009`):** Added `customer_orders.version` via Liquibase `009-add-customer-order-version.yaml` and `@Version` on `CustomerOrder`. Updated `OrderService.applyAction(...)` to call `customerOrderRepository.saveAndFlush(order)` before restoring stock or publishing events, preventing concurrent double-`CANCEL` or `CANCEL`/`SHIP` races. Added `ProductRepository.incrementStock(...)` (`stockQuantity + :quantity`, `version + 1`) and rewrote `OrderService.restoreStockOnCancelledOrder(...)` to aggregate quantities in a `TreeMap` sorted by `productId` ascending, eliminating read-modify-write `409` conflicts against concurrent checkouts.
  - **Transaction-Safe Observer Execution (`OrderEventPublisher`, `AuditLogOrderObserver`, `LowStockAlertObserver`):** Updated `OrderEventPublisher` to publish `OrderEvent` via Spring's `ApplicationEventPublisher` (preserving a fallback constructor for pure unit tests) and dispatch to `OrderObserver`s inside `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)`. Annotated `AuditLogOrderObserver.onOrderEvent` and `LowStockAlertObserver.onOrderEvent` with `@Transactional(propagation = Propagation.REQUIRES_NEW)` so DB side-effects run in isolated post-commit transactions without holding checkout locks or corrupting the caller's Hibernate session.
  - **Production-Safe Build, Profile & Login Defaults (`build.gradle`, `application*.yml`, `AuthController`, `login.html`):** Moved `spring-boot-h2console` and `com.h2database:h2` to `developmentOnly` (+ `testRuntimeOnly` for H2) so production Jib/`bootJar` artifacts exclude H2 and its console. Removed `spring.profiles.default: h2` from `application.yml` (moved to `src/test/resources/application.yml`), and gated `/login` demo account hints behind `app.demo.enabled` (`true` on `h2`, `false` by default). *(Demo Liquibase seed changelogs `002`/`003`/`008` were intentionally kept unconditional for local Postgres convenience.)*
  - **Order Number Collision & TOCTOU Uniqueness Hardening (`TimeConfig`, `CheckoutFacade`, `UserRepository`, `CustomUserDetailsService`, `UserService`, `ProductService`, `CartService`, `DuplicateResourceException`):** Added `TimeConfig` (`@Bean Clock`), injected `Clock` into `CheckoutFacade`, and expanded `orderNumber` random suffix from 4 to 12 hex characters (`ORD-YYYYMMDD-XXXXXXXXXXXX`). Normalized `username` to lowercase consistently and added `findByUsernameIgnoreCase` / `existsByUsernameIgnoreCase` on `UserRepository` + `CustomUserDetailsService`. Added `DuplicateResourceException` (mapped to `409 Conflict` in `ApiExceptionHandler` and `GlobalExceptionHandler`, and caught in `AuthController` / `AdminController` for form UX) and wrapped `saveAndFlush(...)` calls in `CheckoutFacade`, `UserService`, `ProductService`, and `CartService.addToCart` to translate `DataIntegrityViolationException` TOCTOU races into `DuplicateResourceException`.
  - **Admin Cart N+1 & Consumer Cart Duplicate Promotion Query Elimination (`PromotionRepository`, `PromotionService`, `CartService`, `CartController`):** Added `PromotionRepository.findByActiveTrueOrderByPriorityAscIdAsc()` and `PromotionService.getActivePromotionEntities()` / `toPromotionDtos(...)`, plus an overloaded `PromotionService.calculatePricing(PricingContext, List<Promotion>)` sharing a single internal pricing helper with the JPA `Specification` path (`calculatePricing(PricingContext)` kept intact for `CheckoutFacade` and `CartRestController`) and filtering preloaded promotions in memory with identical active, category, currency, minimum-subtotal, and `(priority ASC, id ASC)` rules. Updated `CartService.getAllCustomerCarts(...)` to preload active promotions at most once (and skip when all carts are empty) instead of querying per non-empty cart, added `CartService.getCartSummary(Long, List<Promotion>)`, and updated `CartController.buildCartModelAndView(...)` to load active promotions once for both cart pricing and the active-promotions banner (cutting `GET /cart` from 2 promotion queries to 1).
  - **Tests:** Expanded `SecurityConfigTest` (stateless `/api/**` `401`/`403` JSON, `httpBasic` without CSRF/session, `JSESSIONID` rejected on `/api/**`, `httpBasic` ignored on MVC), added `ApiExceptionHandlerTest` (`400`/`403`/`404`/`409`/`500` RFC 7807 contracts) and `ProductionDefaultsTest`, added `incrementStock` test in `ProductRepositoryTest`, added concurrent `CANCEL`/`CANCEL`, `CANCEL`/`SHIP`, 12-char `orderNumber`, and rollback observer tests in `CheckoutFacadeIntegrationTest`, added preloaded promotion filtering & N+1 regression tests in `PromotionDecoratorAndFactoryTest` and `CartServiceTest`, and updated `OrderAndAuditServiceTest`, `UserServiceAndAuthTest`, `ProductServiceTest`, and `AuthControllerTest`.
- [x] **Phase 10 — End-to-End Pagination (Repositories, Services, REST & MVC)** *(Completed)*
  - **Pagination Bounds, `PaginationUtils` & Unified `PageResponseDto<T>` (`application.yml`, `utils`, `model.dto`):** Configured `spring.data.web.pageable.default-page-size: 12` and `max-page-size: 100`, added `PaginationUtils` (`DEFAULT_PAGE_SIZE = 12`, `MAX_PAGE_SIZE = 100`, `DROPDOWN_PAGE_SIZE = 100`, `unsorted(...)`, `withSort(...)`, `dropdownLimit()`) for service-layer clamping and deterministic sort enforcement, and introduced `PageResponseDto<T>` (`content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`, `hasNext`, `hasPrevious`, `from(Page<T>)`) across both REST and MVC.
  - **Repository Layer & Hibernate Collection-Fetch Pitfall (`CustomerOrderRepository`, `AuditEventRepository`, `ProductRepository`, `UserRepository`, `CartItemRepository`, `PromotionRepository`):** Avoided Hibernate `HHH90003004` in-memory pagination on `CustomerOrderRepository` (`@EntityGraph(attributePaths = "items")`) via a 2-step ID-page + hydration pattern (`findOrderIdsPage`, `findOrderIdsPageByUserId`, and `findWithItemsByIdIn`). Added `Pageable` queries on `AuditEventRepository`, `ProductRepository` (`findAllByOrderByNameAsc(Pageable)` + `JpaSpecificationExecutor`), `UserRepository` (`findAllByRoleOrderByFullNameAsc(UserRole, Pageable)`), and `PromotionRepository` (`findAllByOrderByPriorityAsc(Pageable)`, `findByActiveTrueOrderByPriorityAscIdAsc(Pageable)`). Added `CartItemRepository.findAllByUserIdInOrderByUserIdAscIdAsc(Collection<Long>)` with `@EntityGraph(attributePaths = {"user", "product"})`. Removed all unused unbounded `List` repository methods.
  - **Service Layer (`AuditService`, `OrderService`, `ProductService`, `CartService`, `UserService`, `PromotionService`):** Replaced unbounded `List` list methods with `PaginationUtils`-normalized `Page<...>` methods across all 6 services (`OrderService` re-orders `IN (...)` hydrated orders to match `idPage`, `CartService` paginates customers first and hydrates only current-page `CartItem`s + single promotion preload, `UserService.getAllCustomers()` uses `PaginationUtils.dropdownLimit()` for admin `<select>` filter dropdowns).
  - **REST & MVC Presentation (`ProductRestController`, `OrderRestController`, `AdminRestController`, `PromotionRestController`, `CatalogController`, `OrderController`, `AdminController`, Thymeleaf):** Added `@PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable` and `PageResponseDto<...>` across all REST and MVC list endpoints, updated `CatalogPageDto` to hold `PageResponseDto<ProductDto>`, and added a reusable `pagination(page, prevUrl, nextUrl)` fragment in `fragments/layout.html` (+ `.pagination-*` styles in `styles.css`) preserving active query filters across `catalog.html`, `orders.html`, `admin/audit.html`, `admin/carts.html`, `admin/products.html`, and `admin/promotions.html`.
  - **Tests:** Added `PageResponseDtoTest` and `PaginationUtilsTest`, added service pagination tests in `ProductServiceTest`, `OrderAndAuditServiceTest`, `PromotionServiceAdminTest`, `UserServiceAndAuthTest`, and `CartServiceTest`, added REST & MVC pagination/filter-preservation assertions in `CatalogControllerTest`, `OrderControllerTest`, and `AdminControllerTest`, and migrated existing tests off removed `List` methods (`.\gradlew.bat test` passing — 177 tests).

---

## 7. Verification Plan

### Unit & Slice Tests (per pattern and layer)
1. `SpecificationTest` — isolated `@DataJpaTest` verifying Spring Data JPA `Specification<Product>` SQL predicates (`hasCategory`, `hasPriceBetween`, `containsKeyword`, `isInStock`) and `Specification<Promotion>` SQL predicates (`isActive`, `appliesToCategories`, `eligibleForSubtotal`) plus `and`/`or`/`not`/`unrestricted` composition on H2.
2. `BuilderMappingTest` — fluent `@Builder` construction and Entity ↔ DTO mapping in `MpaiShopMapper`.
3. Isolated `@DataJpaTest` repository tests (e.g., `ProductRepositoryTest`) — custom queries and `BaseEntity` JPA auditing on an isolated embedded H2 database.
4. Service unit tests with Mockito (`ProductServiceTest`, etc.) — business rules, filtering, and exception handling.
5. `PromotionDecoratorAndFactoryTest` *(Phase 3)* — `Percentage`, `BuyTwoGetOne` (`2+1 free`), `Threshold`, bundle stacking by `priority`, and `isBundlePromotion = false` priority-first behavior.
6. `OrderStateTest` *(Phase 4)* — valid transitions (`NEW → PAID → SHIPPED → DELIVERED`, `NEW/PAID → CANCELLED`) and `InvalidOrderStateTransitionException` on illegal transitions.
7. `OrderObserverTest` *(Phase 4)* — observer notifications (`AuditLogOrderObserver`, `LowStockAlertObserver` when stock drops ≤ 3).
8. `MoneyTest` *(Phase 6)* — `Money` arithmetic, `RoundingMode.HALF_UP` scale 2, `compareTo`-based equality, and currency mismatch rejection, alongside updated `SpecificationTest`, `BuilderMappingTest`, `PromotionDecoratorAndFactoryTest`, and `FormValidationTest`.
9. `ProductRepositoryTest` & `PromotionAndCartRepositoryTest` *(Phase 7)* — `@Version` optimistic locking (`ObjectOptimisticLockingFailureException`), atomic conditional `decrementStockIfAvailable`, `@EntityGraph` eager loading (`findWithProductById`), single-query `deleteByIdReturningCount`, and SQL-level `LOW_STOCK_ALERT` filtering.
10. `UserServiceAndAuthTest`, `SecurityConfigTest`, & `AuthControllerTest` *(Phases 8 & 9)* — `UserService` registration (lowercase normalization + `DuplicateResourceException` on TOCTOU race) & `CustomUserDetailsService` (case-insensitive lookup) + `AuditAware` resolution, role-based access control (`403` for `CUSTOMER` on `/admin/**`, `/admin/carts`, and `SHIP`/`DELIVER`; `403` for `ADMIN` on `/cart/**`), `ADMIN` redirect to `/admin/products`, unified 5-tab `adminSubnav`, consumer stock pill hiding, login/registration/CSRF flows, stateless `/api/**` `401`/`403` JSON `ProblemDetail`, `httpBasic` without session/CSRF, and rejection of `JSESSIONID` cookies on `/api/**`.
11. `ApiExceptionHandlerTest` & `ProductionDefaultsTest` *(Phase 9)* — RFC 7807 `ProblemDetail` (`application/problem+json`) verification across `400`/`403`/`404`/`409`/`500` on `presentation.rest` endpoints, and verification that `/login` hides demo account hints when `app.demo.enabled=false`.
12. `PageResponseDtoTest` & `PaginationUtilsTest` *(Phase 10)* — `PageResponseDto.from(Page<T>)` mapping and null safety, `PaginationUtils` `DEFAULT_PAGE_SIZE = 12` / `MAX_PAGE_SIZE = 100` clamping, sort stripping/enforcement, and `dropdownLimit()`.

### Integration & End-to-End Verification
1. `ProiectMpaiApplicationTests` — Spring context startup on `h2`, Liquibase migrations (including Phase 7 `005-add-indexes.yaml` & `006-add-product-version.yaml`, Phase 8 `007`/`008`, and Phase 9 `009-add-customer-order-version.yaml`), and initial seed data.
2. `CatalogControllerTest`, `CartControllerTest`, `OrderControllerTest`, `AdminControllerTest`, `WebMvcFlowIntegrationTest` — `MockMvc` verification of Thymeleaf pages, POST actions, REST JSON contracts (nested `MoneyDto` in Phase 6 and paginated `PageResponseDto` in Phase 10), MVC pagination controls & filter preservation across page links, and multi-user cart/order isolation in Phase 8.
3. `CheckoutFacadeIntegrationTest` *(Phases 4, 7 & 9)* — end-to-end flow: cart → stacked promotions → `CheckoutFacade.placeOrder(...)` → atomic stock decrement, `Clock`-backed 12-char `orderNumber`, cart cleared, order saved, `AuditEvent` records persisted post-commit, multithreaded concurrent stock decrement race-condition checks, concurrent `CANCEL`/`CANCEL` and `CANCEL`/`SHIP` optimistic-lock race checks, `AFTER_COMMIT` rollback observer non-execution check, and atomic sorted stock restoration on `CANCEL`.
4. Full suite `.\gradlew.bat clean test`, manual UI/Postman verification on `h2` (`--spring.profiles.active=h2`) and `postgres` (`--spring.profiles.active=postgres`), plus Jib & Docker Compose build check.
