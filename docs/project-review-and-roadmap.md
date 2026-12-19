# Project Review & Enterprise Extension Roadmap — Online Store with Configurable Promotions (MPAI)

> **Scope of this review:** Full-stack audit of `com.csie.proiectmpai` (all 59 domain/repository/liquibase files, 33 service/pattern files, configuration, REST API, MVC controllers, Thymeleaf templates, Docker/Gradle setup, and all 23 test classes) evaluated against [`implementation-plan.md`](implementation-plan.md).

---

## 1. Executive Summary & Plan Alignment

**Project:** Online Store with Configurable Promotions (MPAI Topic 3) — built on **Java 25**, **Spring Boot 4.2.0** (Virtual Threads enabled, `open-in-view: false`, `ddl-auto: validate`), **Spring Data JPA**, **Liquibase** (`001`–`008`), **Spring Security**, **Thymeleaf + REST API**, and **Google Jib + Docker Compose**.

All **8 planned phases** in `docs/implementation-plan.md` and all **7 distinct design patterns** are implemented cleanly, cohesively, and without architectural drift:

| Pattern | Category | Implementation | Verdict |
|---|---|---|---|
| **Specification** | Mandatory | `ProductSpecification`, `PromotionSpecification` (`JpaSpecificationExecutor`) | **Strong** (DB-level Criteria SQL; minor wildcard/currency gaps) |
| **Builder** | Creational | Lombok `@Builder` across entities/DTOs + `MpaiShopMapper` | **Strong** (stateless, clean separation) |
| **Factory Method** | Creational | `PromotionDecoratorFactory` + `PromotionFactoryProvider` (`EnumMap`) | **Strong** (Open/Closed Principle) |
| **Decorator** | Structural | `CartPricing`, `BaseCartPricing`, `PromotionDecorator`, 3 decorators | **Strong** (minor stacking-base & currency consistency gaps) |
| **Facade** | Structural | `CheckoutFacade.placeOrder(...)` | **Good** (transactional, deadlock-safe; slightly over-coupled) |
| **State** | Behavioral | `OrderState`, 5 concrete states, `OrderStateResolver` | **Strong** (exhaustive `switch`, domain exception) |
| **Observer** | Behavioral | `OrderEventPublisher`, `AuditLogOrderObserver`, `LowStockAlertObserver` | **Good** (clean decoupling; synchronous in-TX hazard) |

### Readiness Scorecard

| Dimension | Rating | Summary |
|---|---|---|
| **Architecture & Design Patterns** | **9 / 10** | Textbook 4-layer separation (`model`, `repository`, `service`, `presentation`) + clean 7-pattern collaboration. |
| **Domain Modeling & `Money` VO** | **8.5 / 10** | `@Embeddable Money` with `HALF_UP` scale 2, `OrderItem` historical snapshots, strict non-`@Data` entities; entity `equals`/`hashCode` and `BaseEntity` timestamps need hardening. |
| **Concurrency & DB Performance** | **7.5 / 10** | Deadlock-safe `productId`-sorted atomic stock decrement (`Product.@Version`); `CustomerOrder` lacks `@Version`, `CANCEL` stock restoration is read-modify-write, and list queries lack pagination. |
| **Security & REST API** | **6.5 / 10** | Solid RBAC & IDOR protection on MVC, but CSRF is disabled on `/api/mpai/shop/**` while sharing cookie sessions, and `/api/**` lacks `@RestControllerAdvice` (`ProblemDetail`). |
| **Presentation & UX** | **8 / 10** | XSS-safe Thymeleaf, role-aware navbar/subnav, open-redirect protection; minor zero-stock badge bug, unconditional demo credentials on `login.html`, no delete confirmations. |
| **Test Suite** | **7.5 / 10** | 23 test classes with multithreaded concurrency & security tests; lacks Testcontainers/Postgres tests, REST error contract tests, and `@WebMvcTest` slicing. |
| **Cloud / Production Readiness** | **4.5 / 10** | Jib + Docker Compose work locally, but H2 console is bundled in the jar, `h2` is the default profile, demo passwords seed unconditionally, and there is no TLS/reverse proxy/observability/rate limiting. |

---

## 2. What Is Done Well (Strengths)

### 2.1 Design Patterns & Clean Architecture
- **State Pattern (`service/state/*`)**: `OrderState` (`OrderState.java:8-38`) defines default transition methods throwing a domain-specific `InvalidOrderStateTransitionException` and routes actions through an exhaustive `switch` expression (`OrderState.java:30-37`). Concrete states (`NewOrderState`, `PaidOrderState`, `ShippedOrderState`, `DeliveredOrderState`, `CancelledOrderState`) only override valid transitions and return immutable `List.of(...)` for `allowedActions()`. `OrderStateResolver` (`OrderStateResolver.java:17-22`) auto-discovers all `OrderState` Spring beans into an `EnumMap<OrderStatus, OrderState>`.
- **Decorator Pattern (`service/promotion/*`)**: `PromotionDecorator` (`PromotionDecorator.java:16-80`) cleanly combines Decorator + Template Method: handles eligibility (`isEligible`, lines 43–52), zero/negative short-circuiting (lines 29–31), discount capping at `current.getFinalTotal()` via `rawDiscount.min(current.getFinalTotal())` (line 55), and immutable list copying (`new ArrayList<>(current.getAppliedDiscounts())`, line 57).
- **Factory Method + Registry (`service/promotion/factory/*`)**: `PromotionFactoryProvider` (`PromotionFactoryProvider.java:13-35`) auto-registers `PromotionDecoratorFactory` beans into an `EnumMap<PromotionType, PromotionDecoratorFactory>`, adhering to the Open/Closed Principle.
- **Specification Pattern (`model/specification/*`)**: `ProductSpecification` and `PromotionSpecification` push filtering and sorting directly to SQL via Spring Data JPA Criteria queries using centralized field constants (`Constants.java:45-59`). `PromotionSpecification.eligibleForSubtotal` (`PromotionSpecification.java:36-54`) checks both `minOrderAmount` and `minOrderCurrency`.
- **Observer Pattern (`service/observer/*`)**: `OrderEventPublisher` (`OrderEventPublisher.java:12-54`) uses a thread-safe `CopyOnWriteArrayList<OrderObserver>`, auto-wires all `OrderObserver` beans, and wraps each observer call in `try/catch` (lines 43–51).
- **Facade & Builder (`service/CheckoutFacade.java`, `service/MpaiShopMapper.java`)**: `CheckoutFacade.placeOrder(...)` (`CheckoutFacade.java:48-74`) orchestrates cart validation, promotion calculation, stock decrement, order persistence, cart clearing, event publication, and optional immediate payment inside a single `@Transactional` boundary. `MpaiShopMapper` (`MpaiShopMapper.java:20-219`) is pure, stateless, and free of repository dependencies.

### 2.2 Domain Modeling, `Money` Value Object & JPA Discipline
- **No `@Data` on JPA entities**: All 7 entities (`AuditEvent`, `CartItem`, `CustomerOrder`, `OrderItem`, `Product`, `Promotion`, `User`) use explicit `@Getter`, `@Setter`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor`, and `@ToString` excluding lazy associations and secrets (`User.java:14` excludes `passwordHash`).
- **Lazy associations & aggregate integrity**: `CartItem.product` (`:35`), `CartItem.user` (`:42`), `CustomerOrder.user` (`:68`), and `OrderItem.order` (`:23`) all enforce `FetchType.LAZY, optional = false`. `CustomerOrder.addItem` (`CustomerOrder.java:76-79`) synchronizes both sides of the relationship with `CascadeType.ALL, orphanRemoval = true`.
- **Historical order snapshotting**: `OrderItem` (`OrderItem.java:27-48`) stores `productId` (nullable FK with `onDelete: SET NULL` in `001-create-schema.yaml:312-318`), `productName`, `unitPrice`, and `lineTotal`, preserving order history if a product is later edited or deleted.
- **`Money` Value Object (`model/valueobject/Money.java`)**: `@Embeddable` with `@NoArgsConstructor(access = AccessLevel.PROTECTED)` (`:18`), no setters, `DEFAULT_SCALE = 2` and `RoundingMode.HALF_UP` enforced on construction (`:21-22, 31-36`), currency mismatch checks (`requireSameCurrency`, `:54-65`), `BigDecimal`-safe `equals` (`compareTo == 0`, `:125-139`) and `hashCode` (`stripTrailingZeros()`, `:142-152`). `MoneyDto.amount` (`MoneyDto.java:17-18`) uses `@JsonFormat(shape = JsonFormat.Shape.STRING)` to prevent floating-point precision loss in JSON.
- **Single source of truth for RBAC actions**: `OrderAction` (`OrderAction.java:10-22`) encapsulates `Set<UserRole> allowedRoles` and `isAllowedFor(UserRole)`, eliminating duplicated role checks across controllers and services.
- **Auditing**: `BaseEntity` (`BaseEntity.java:18-42`) centralizes `createdAt`, `createdBy`, `updatedAt`, and `updatedBy`; `AuditAware.getCurrentAuditor()` (`audit/AuditAware.java:17-27`) safely handles `null`, unauthenticated, and `AnonymousAuthenticationToken` contexts before falling back to `"MPAI_DB_AUDITOR"`.

### 2.3 Database, Indexing & Concurrency Safety
- **Incremental declarative Liquibase migrations (`001`–`008`)**: Clean schema evolution including multi-step data migrations (`004-add-monetary-amount-columns.yaml:70-99` migrating `discount_value` before dropping it; `007`+`008` adding nullable `customer_orders.user_id`, backfilling, then enforcing `NOT NULL`).
- **Targeted indexing (`005-add-indexes.yaml`, `007-add-users-and-roles.yaml:142-150`)**: Composite and descending indexes aligned with actual repository `ORDER BY` clauses (e.g., `idx_audit_events_order_number_created_at_id`, `idx_customer_orders_user_created_at`, `idx_promotions_active_priority`, and explicit FK indexes on `order_items`).
- **N+1 prevention & single-query deletes**: `@EntityGraph` on `CartItemRepository` (`:19-26`) and all 6 read methods of `CustomerOrderRepository` (`:14-30`); single-query ownership-enforced `CartItemRepository.deleteByIdAndUserIdReturningCount` (`:33`); null-safe `COALESCE(SUM(c.quantity), 0)` in `getTotalQuantityByUserId` (`:28-29`).
- **Deadlock-safe atomic stock decrement**: `CheckoutFacade.decrementStockAndCollectAffectedProducts` (`CheckoutFacade.java:159-182`) sorts cart items by `productId` before updating to prevent lock-ordering deadlocks, calls `ProductRepository.decrementStockIfAvailable` (`ProductRepository.java:21-29` with `WHERE stockQuantity >= :quantity`, `p.version = p.version + 1`, `flushAutomatically = true, clearAutomatically = true`), and re-reads fresh stock for `LowStockAlertObserver`.

### 2.4 Security, Presentation & Testing
- **Dual `SecurityFilterChain` isolation (`config/SecurityConfig.java`)**: `@Order(1)` `@Profile("h2")` isolates `/h2-console/**` from `@Order(2)` main app security (`:27-37`), which enforces `BCryptPasswordEncoder`, deny-by-default `.anyRequest().authenticated()`, role-aware login redirect (`ROLE_ADMIN` → `/admin/products`), and clean logout with `JSESSIONID` deletion.
- **IDOR & open-redirect protection**: `CartController`, `OrderController`, `CartRestController`, and `OrderRestController` derive `userId`/`role` from `@AuthenticationPrincipal CustomUserDetails`. `OrderService` throws `EntityNotFoundException` on cross-user lookups (preventing order enumeration). `CartController.addToCart` (`:83`) whitelists `redirectTo` (`"/cart".equals(redirectTo) ? "/cart" : "/catalog"`).
- **XSS-safe Thymeleaf & error handling**: Templates use `th:text`/`th:value`/`th:errors` exclusively (zero `th:utext` or unescaped `[(...)]`), `sec:authorize` role-aware navigation, consumer stock-status pills (`In Stock`/`Low Stock`/`Out of Stock`) hiding exact counts from customers (`catalog.html:124-129`), and dual-compatible `error.html` (`:9-13`). `GlobalExceptionHandler` (`:15-69`) hides stack traces on `500` errors, and `GlobalModelAttributes` (`:21-23`) skips `cartCount` queries for anonymous/admin users.
- **Strong 23-class test pyramid**: Covers unit tests (`MoneyTest`, `OrderStateTest`, `FormValidationTest`, `BuilderMappingTest`), Mockito service tests, `@DataJpaTest` repository/specification tests (`SpecificationTest`, `ProductRepositoryTest`, `PromotionAndCartRepositoryTest`), and `@SpringBootTest` integration/security/multithreaded concurrency tests (`CheckoutFacadeIntegrationTest`, `SecurityConfigTest`, `WebMvcFlowIntegrationTest`).

---

## 3. Things to Improve (Bugs, Risks & Technical Debt)

### 3.1 High Priority — Security, Correctness & Concurrency

1. **CSRF Vulnerability on `/api/mpai/shop/**` & Mixed Auth in One `SecurityFilterChain` (`config/SecurityConfig.java:61-92`)**
   - **Issue:** `.csrf(csrf -> csrf.ignoringRequestMatchers("/api/mpai/shop/**"))` disables CSRF on the **same `SecurityFilterChain`** that uses stateful `formLogin()` (`JSESSIONID` cookie). A logged-in customer or admin visiting a malicious site can be tricked into submitting cross-site `POST` requests to `/api/mpai/shop/cart/checkout`, `/api/mpai/shop/orders/{id}/actions/CANCEL`, or `/api/mpai/shop/admin/products`. Furthermore, mixing `httpBasic()` and `formLogin()` in one chain causes unauthenticated browser-like API calls to receive `302` redirects to `/login` instead of `401 Unauthorized`, and allows Basic Auth requests to create/reuse HTTP sessions. `application.yml` also lacks explicit `server.servlet.session.cookie.same-site=lax` (or `strict`), `http-only=true`, and `secure=true`.
   - **Fix:** Split API security into a dedicated `@Order(2)` `SecurityFilterChain` with `.securityMatcher("/api/**")`, `SessionCreationPolicy.STATELESS`, token/Basic auth, and a JSON `401` `AuthenticationEntryPoint` (leaving `@Order(3)` stateful `formLogin` with full CSRF enabled for MVC).

2. **No REST `@RestControllerAdvice` / RFC 7807 `ProblemDetail` Handling (`presentation/advice/GlobalExceptionHandler.java:15`)**
   - **Issue:** `GlobalExceptionHandler` is scoped to `@ControllerAdvice(basePackages = "com.csie.proiectmpai.presentation.controller")`, leaving `com.csie.proiectmpai.api` with zero exception handlers (`spring.mvc.problemdetails.enabled` is also unset). Throwing `EntityNotFoundException` (`404`), `IllegalArgumentException`/`IllegalStateException`/`InvalidOrderStateTransitionException` (`400`), or `ObjectOptimisticLockingFailureException` (`409`) from any `/api/mpai/shop/**` endpoint falls through to `BasicErrorController` as `500 Internal Server Error`.
   - **Fix:** Add a `@RestControllerAdvice(basePackages = "com.csie.proiectmpai.api")` returning RFC 7807 `ProblemDetail` payloads with proper HTTP status codes (`400`, `403`, `404`, `409`, `500`).

3. **Double Stock Restoration & State-Transition Race on `CustomerOrder` (`model/entity/CustomerOrder.java`, `service/OrderService.java:85-161`)**
   - **Issue:** `CustomerOrder` has **no `@Version`** field, and `OrderService.findOrderForUser` (`:111-117`) uses no pessimistic lock or conditional status `UPDATE`. Two concurrent `CANCEL` requests on a `NEW`/`PAID` order can both read `previousStatus = NEW`, both pass `orderStateResolver.transition`, and **both execute `restoreStockOnCancelledOrder(order)` — double-restoring inventory**. Concurrent `SHIP` and `CANCEL` can similarly race.
   - **Issue (Stock Restoration):** `OrderService.restoreStockOnCancelledOrder` (`:129-161`) uses unsorted read-modify-write (`findAllById` + `product.setStockQuantity(...)` + `saveAll`), which triggers `ObjectOptimisticLockingFailureException` whenever a concurrent checkout decrements the same `Product` (`@Version`).
   - **Fix:** Add `@Version` (or a conditional `UPDATE CustomerOrder SET status = :next WHERE id = :id AND status = :expected`) on `CustomerOrder`, and replace read-modify-write stock restoration with a `productId`-sorted atomic JPQL `UPDATE Product p SET p.stockQuantity = p.stockQuantity + :qty, p.version = p.version + 1 WHERE p.id = :id`.

4. **Synchronous Observer Execution Inside `@Transactional` (`CheckoutFacade.java:48-63`, `OrderService.java:84-109`, `OrderEventPublisher.java:29-53`)**
   - **Issue:** `orderEventPublisher.publish(...)` runs synchronously inside the active DB transaction. Although `OrderEventPublisher.publish` catches `Exception` (`:45`), a `PersistenceException`/`DataAccessException` from `AuditLogOrderObserver` (`:24`) or `LowStockAlertObserver` (`:40`) can still corrupt the Hibernate session or mark the transaction rollback-only (`UnexpectedRollbackException`). Conversely, any future non-DB observer (email, webhook) would fire before commit even if `markOrderPaidAtCheckout` (`CheckoutFacade.java:61`) later rolls back the transaction. Synchronous execution also holds `Product` row locks longer.
   - **Fix:** Publish domain events via Spring's `ApplicationEventPublisher` and handle side-effects in `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` (or a Transactional Outbox + Kafka; see Section 4.1).

5. **Production-Unsafe Defaults & Unconditional Demo Seeding (`build.gradle:34,40`, `application.yml:5`, `002`/`003`/`008`, `templates/login.html:41-46`)**
   - **Issue:** `spring-boot-h2console` (`implementation`) and `h2` (`runtimeOnly`) are packaged into the production Jib image. Because `application.yml:5` sets `spring.profiles.default: h2`, any deployment that omits `SPRING_PROFILES_ACTIVE=postgres` boots with an unauthenticated `/h2-console/**` (`permitAll()`).
   - **Issue:** `008-seed-users-and-backfill-orders.yaml:6-32` inserts `admin`, `andreiciocan`, and `mateiciobanu` with hardcoded BCrypt hashes unconditionally (no Liquibase `context: dev,demo`), alongside `002` and `003`. `login.html:41-46` also renders the demo usernames and passwords unconditionally in all environments.
   - **Fix:** Gate demo changelogs with `context: dev,demo`, gate `login.html` demo hints behind `@Profile("h2")` / environment flag, default `application.yml` to a safe profile (or fail fast if DB config is missing), and exclude `h2console` from production builds.

6. **Order Number Collisions & TOCTOU Uniqueness Races (`CheckoutFacade.java:212-223`, `UserService.java:25-51`, `ProductService.java:106-112`, `CartService.java:154-167`)**
   - **Issue:** `generateUniqueOrderNumber()` generates only 4 hex characters (`16` bits = 65,536 combinations/day; ~50% collision probability at ~300 orders/day by birthday paradox) and uses `existsByOrderNumber` + `save` (TOCTOU race under concurrent checkouts). It also uses `LocalDate.now()` without an injected `Clock`.
   - **Issue:** `UserService.registerCustomer` (`existsByUsername`/`existsByEmail` → `save`), `ProductService.ensureUniqueSku` (`findBySkuIgnoreCase` → `save`), and `CartService.addToCart` (concurrent first-time add of same product) all have check-then-insert races that throw unhandled `DataIntegrityViolationException` (`500`). Additionally, `UserService` lowercases `email` (`:28`) while `UserRepository` queries `username` case-sensitively (`:14-18`), allowing `"Admin"` vs `"admin"` inconsistencies.
   - **Fix:** Use a DB sequence or 8–12 char ULID/random suffix for `orderNumber`, inject `Clock`, normalize `username` case consistently, and catch `DataIntegrityViolationException` to translate unique constraint violations into `409 Conflict` domain exceptions.

---

### 3.2 Medium Priority — Architecture, Data, API & Testing

7. **Promotion Stacking & Pricing Edge Cases (`PromotionService.java:171-254`, `PercentageDiscountDecorator.java:31-45`, `BuyTwoGetOneDecorator.java:18-39`)**
   - **Inconsistent discount base:** In `PercentageDiscountDecorator.resolveDiscountBaseAmount` (`:31-45`), cart-wide percentage discounts (`targetCategory == null`) apply to the running `current.getFinalTotal()`, whereas category-scoped percentage discounts apply to the **original undiscounted** `PricingLineItem::getLineTotal`. `BuyTwoGetOneDecorator.computeDiscount` (`:35`) also credits full original `item.getUnitPrice()`. Stacking a cart-wide percentage discount with category/B2G1 discounts can over-discount items.
   - **B2G1 per-line-item only:** `BuyTwoGetOneDecorator` (`:25-36`) computes `item.getQuantity() / 3` per distinct product rather than across products in the same `targetCategory`.
   - **Non-deterministic tie-breaking & greedy exclusive skip:** `PromotionService.findEligiblePromotions` (`:178`) sorts only by `priority ASC` without a secondary `id ASC` tie-breaker. Exclusive promotions (`isBundlePromotion = false`) are greedily skipped if any higher-priority bundle promotion already applied (`shouldSkipExclusivePromotion`, `:220-227`), even if the exclusive promotion yields a larger discount.
   - **O(N²) chain re-evaluation:** `PromotionService.tryApplyPromotion` (`:229-254`) calls `candidateChain.calculate(context)` on every candidate, re-running `BaseCartPricing` and all prior decorators on each step.
   - **Currency gaps:** `RON` is hardcoded in `MpaiShopMapper` (`:148, 175, 177`), `ProductService.updateProduct` (`:84`), `PromotionService.updatePromotion` (`:95, 97`), `CartService` (`:105, 127`), `CheckoutFacade` (`:123`), and `BaseCartPricing` (`:26`). `ThresholdDiscountDecorator` (`:18`) checks currency compatibility, but `BuyTwoGetOneDecorator` (`:35`) and `PercentageDiscountDecorator` (`:43`) do not.

8. **Missing Pagination & Admin Cart N+1 Promotions**
   - `AuditService`, `OrderService.getAllOrders` (with `@EntityGraph(attributePaths = "items")`), `ProductService`, `CartService.getAllCustomerCarts`, `UserService.getAllCustomers`, and all REST/MVC list endpoints return unbounded `List`s. As orders and audit events grow, this risks high memory pressure / OOM.
   - `CartService.getAllCustomerCarts` (`CartService.java:40-69`) fetches `CartItem`s in bulk (`:55`) but calls `buildCartSummaryFromItems(...)` (`:66`) per customer, invoking `promotionService.calculatePricing(context)` → `promotionRepository.findAll(...)` once per non-empty cart.

9. **JPA Entity, Auditing & Schema Hardening**
   - **Entity `equals`/`hashCode` (`AuditEvent`, `CartItem`, `CustomerOrder`, `OrderItem`, `Product`, `Promotion`, `User`):** Using `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` on a DB-generated `@Id` causes transient (`id == null`) entities to collide in `Set`/`Map`, mutates `hashCode()` after persist, and is not Hibernate-proxy-safe (`Hibernate.getClass(this)` + non-null `id` check with constant `hashCode()` is the safe pattern).
   - **`BaseEntity` (`BaseEntity.java:18-42`) & `AuditEvent` (`AuditEvent.java:29`):** Uses timezone-naive `LocalDateTime`/`TIMESTAMP` instead of `Instant`/`TIMESTAMPTZ`; `BaseEntity` is non-`abstract`; `updatedAt`/`updatedBy` have `insertable = false` yet `AuditingEntityListener` populates them in Java memory on `@PrePersist` (diverging from `NULL` in DB). `AuditEvent` is append-only and should be `@Immutable` without mutable `updatedAt`/`updatedBy` fields or `@Setter`.
   - **Liquibase & DB constraints:**
     - Missing `CHECK` constraints (`products.price > 0`, `stock_quantity >= 0`, `cart_items.quantity > 0`, `order_items.quantity > 0`, `promotions.discount_percentage BETWEEN 0 AND 100`, and `(discount_amount IS NULL) = (discount_currency IS NULL)` / `(min_order_amount IS NULL) = (min_order_currency IS NULL)` to prevent half-null `Money` hydration).
     - No `rollback` blocks in changelogs `001`–`008`; destructive `dropTable` on `cart_items` in `007-add-users-and-roles.yaml:70-71` (would wipe live carts).
     - Missing indexes: `cart_items(product_id)` for `ON DELETE CASCADE`, functional `LOWER(sku)` for `ProductRepository.findBySkuIgnoreCase`, and `users(role, full_name)` for `findAllByRoleOrderByFullNameAsc`.
   - **`Money` (`model/valueobject/Money.java`):** `isZero`, `isPositive`, `isNegative`, `isZeroOrNegative`, `add`, `subtract`, `multiply`, `percentage`, `min`, `max`, and `compareTo` do not guard against `this.amount == null` (unlike `equals`/`hashCode`/`requireSameCurrency`), and `multiply`/`percentage` accept negative values without validation.

10. **Specification & Repository Subtleties**
    - **SQL `LIKE` wildcard injection & locale:** `ProductSpecification.containsKeyword` (`:39-51`) does not escape `%`, `_`, or `\` in user keywords and uses `toLowerCase()` without `Locale.ROOT`.
    - **Missing currency filter:** `ProductSpecification.hasPriceBetween` (`:23-37`) filters on `price.amount` without checking `price.currencyCode`.
    - **Stale L1 cache on `@Modifying` deletes:** `CartItemRepository.deleteByIdAndUserIdReturningCount` and `deleteAllByUserId` (`:31-37`) omit `clearAutomatically = true, flushAutomatically = true`.
    - **Auditing bypass & negative quantity guard:** `ProductRepository.decrementStockIfAvailable` (`:21-29`) bypasses `AuditingEntityListener` (so `products.updated_at`/`updated_by` are not updated) and lacks `AND :quantity > 0`.

11. **REST API, Validation & Authorization Hardening**
    - **Inactive promotions exposed publicly:** `SecurityConfig.java:47-49` permits `GET /api/mpai/shop/promotions/**`, which exposes `PromotionRestController` `GET /api/mpai/shop/promotions` returning *all* promotions including inactive drafts.
    - **Input validation gaps:** `AddToCartRequestDto.quantity` (`:19-21`) has `@Min(1)` without `@NotNull` (explicit `"quantity": null` bypasses `@Builder.Default`); `UpdateCartItemRequestDto.quantity` (`:15-16`) has `@NotNull` without `@Min(0)`; `CatalogFilterForm` (`:15-29`) and `ProductRestController` (`:30-45`) do not validate negative prices or `minPrice <= maxPrice`; `RegistrationForm` (`:31, 35`) allows 6-character passwords.
    - **REST conventions & defense-in-depth:** Enable `@EnableMethodSecurity` (`@PreAuthorize`) alongside URL matchers; add `springdoc-openapi` for Swagger/OpenAPI docs; return `201 Created` + `Location` header on `CartRestController.addToCart` (`:38-45`) and `Location` headers on `AdminRestController` `201` responses; rename `/orders/{orderNumber}/by-number` (`OrderRestController.java:39`) to `/orders/by-number/{orderNumber}`.

12. **Service Coupling & Domain Exceptions**
    - Replace generic `IllegalArgumentException`/`IllegalStateException` (`CheckoutFacade`, `CartService`, `ProductService`, `UserService`, `OrderStateResolver`, `PromotionFactoryProvider`) with typed domain exceptions (`InsufficientStockException`, `DuplicateResourceException`, `EmptyCartException`, etc.).
    - `CheckoutFacade` (`:38-47`) injects 8 dependencies (including 4 repositories directly) and duplicates `PricingContext` construction (`:114-131`) from `CartService` (`:81-89, 122-135`).
    - `UserService.registerCustomer` returns the JPA `User` entity (containing `passwordHash`) instead of a DTO; `AuditService.getCustomerEventsForOrder` (`:59-67`) does not verify order ownership at the service layer; `ProductService.deleteProduct` (`:93-98`) does not handle `CartItem` FK references gracefully.

13. **Test Suite Gaps (`src/test/**`)**
    - **No Testcontainers / PostgreSQL integration tests:** All 23 test classes run on H2 (`MODE=PostgreSQL`). Real PostgreSQL Liquibase migrations, indexes, `CHECK` constraints, and row locking are untested.
    - **No `api/` REST test suite or error contract tests:** Missing tests for REST `400` validation errors, `404`, `409`, `401` (vs `302`), and HTTP Basic auth (valid & invalid).
    - **Negative security & `GlobalExceptionHandler` gaps:** `SecurityConfigTest` does not test anonymous `/api/mpai/shop/**` access, cross-user REST order/audit access, or that `h2SecurityFilterChain` is inactive under `postgres`. `GlobalExceptionHandler` error views (`400`/`403`/`404`/`409`/`500`) have no dedicated tests.
    - **Heavy `@SpringBootTest` controller tests:** All 5 MVC controller test classes spin up full Spring contexts with distinct H2 URLs instead of fast `@WebMvcTest` slices.

---

### 3.3 Low Priority — UI & Code Polish
- **Redundant `cartCount` DB query:** `GlobalModelAttributes.cartCount` (`:17-25`) executes on `POST` redirects and on `GET /cart` (where `CartController.buildCartModelAndView:68` immediately overwrites it).
- **Lost form state & 409 UX:** `AdminController.saveProduct`/`savePromotion` (`:82-84, 135-137`) redirect on `IllegalArgumentException`, losing entered form fields; `CartController.checkout` (`:58-61`) lets `ObjectOptimisticLockingFailureException` render `error.html` instead of redirecting to `/cart` with a retryable flash message.
- **Zero-stock badge bug (`admin/products.html:111-113`):** `product.stockQuantity <= 3 ? 'badge-low-stock' : 'badge-in-stock'` renders `0` stock as `badge-low-stock` instead of `badge-out-of-stock`.
- **Missing UI confirmations:** Delete product/promotion, clear cart, and cancel order execute immediately without a confirmation dialog.
- **Minor code hygiene:**
  - `GlobalExceptionHandler` (`:22, 32, 50`) passes raw `ex.getMessage()` to the view.
  - Read paths in `CartService`, `ProductService`, and `PromotionService` log at `INFO` instead of `DEBUG`.
  - `OrderStateResolver` (`:8, 19-21`) has an unused `HashMap` import and silently overwrites duplicate `OrderStatus` keys (same in `PromotionFactoryProvider`).
  - `LowStockAlertObserver` (`:16, 40`) hardcodes `LOW_STOCK_THRESHOLD = 3` and calls `save()` in a loop instead of `saveAll()`.
  - `PricingContext`, `PricingBreakdown`, and `PricingLineItem` live in `model.dto` but reference the JPA `@Embeddable` `Money` instead of `MoneyDto`.
  - `CatalogPageDto.categories` (`:18`) uses a mutable array `ProductCategory[]` instead of `List<ProductCategory>`.
  - `ShopUtils.trimOrNull` (`:12-14`) returns `""` instead of `null` for whitespace-only strings.
  - `ProductSpecification` and `PromotionSpecification` have public `@NoArgsConstructor` instead of `private` constructors.
  - Demo customer names in `003-seed-demo-orders.yaml` ("Andrei Popescu", "Maria Ionescu") do not match the seeded users in `008-seed-users-and-backfill-orders.yaml` ("Andrei Ciocan", "Matei Ciobanu").

---

## 4. Directions for Extension (Enterprise & Production Roadmap)

### 4.1 Event-Driven Audit & Notifications with Apache Kafka (+ Transactional Outbox)
Currently, `OrderEventPublisher` invokes `AuditLogOrderObserver` and `LowStockAlertObserver` synchronously inside the checkout/order transaction. Moving to **Apache Kafka** decouples the core transactional path from audit archival, notifications, and analytics.

- **Solve the Dual-Write Problem via the Transactional Outbox Pattern:**
  - Do **not** call `kafkaTemplate.send(...)` directly inside `@Transactional` (if Kafka succeeds and the DB rolls back, or vice versa, data diverges).
  - Add an `outbox_events` table (`id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload_json`, `created_at`, `published_at`) written in the **exact same DB transaction** as `CustomerOrder`.
  - Relay outbox rows to Kafka using either **Debezium CDC** (reading PostgreSQL WAL) or a lightweight **Outbox Poller** (`@Scheduled` with `FOR UPDATE SKIP LOCKED`) that marks rows published.
- **Topic & Partitioning Design:**
  - `shop.orders.events.v1` — keyed by `orderNumber` so all lifecycle events (`NEW` → `PAID` → `SHIPPED` → `DELIVERED`/`CANCELLED`) for the same order land on the same partition in strict order.
  - `shop.inventory.alerts.v1` — keyed by `productId` for `LOW_STOCK_ALERT` events.
  - `shop.audit.events.v1` — immutable compliance/audit stream.
- **Schema Governance & Reliability:**
  - Define event contracts using **JSON Schema** or **Avro + Confluent Schema Registry** with backward compatibility.
  - **Idempotent Consumers:** Store processed `eventId`s in a `processed_events` table (or Redis) so at-least-once Kafka delivery never creates duplicate audit rows or duplicate emails.
  - **Error Handling:** Configure Spring Kafka `DefaultErrorHandler` with exponential backoff + **Dead Letter Topics (`*.DLT`)** for poison-pill messages.
  - **Independent Consumer Groups:** `audit-writer-group` (persists to `audit_events` / cold S3 archival), `notification-group` (sends order confirmation / shipping emails), and `analytics-group` (real-time revenue & promotion conversion metrics).

### 4.2 Decoupled Frontend (SPA) with JWT & Bearer Token Authentication
To replace or complement the server-rendered Thymeleaf UI with a separate **React / Angular / Vue** frontend:

- **API Versioning & Contract:**
  - Version the REST API (`/api/v1/products`, `/api/v1/cart`, `/api/v1/orders`, `/api/v1/admin/**`) and add `springdoc-openapi-starter-webmvc-ui` to generate an OpenAPI 3.1 spec.
  - Use `openapi-typescript` / `orval` in the frontend repo to auto-generate type-safe API clients and DTO types (preserving `MoneyDto` string amounts).
- **Stateless JWT Security Architecture:**
  - Configure a dedicated `SecurityFilterChain` for `/api/v1/**` with `SessionCreationPolicy.STATELESS`, CSRF disabled (safe only when auth is via `Authorization: Bearer <token>` and **not** cookies), and an RFC 7807 `401 Unauthorized` `AuthenticationEntryPoint`.
  - **Option A (Self-Hosted JWT):** Use **Spring Security OAuth2 Resource Server** (`.oauth2ResourceServer(oauth2 -> oauth2.jwt(...))`) with **asymmetric RS256/ES256** keypairs (JWKS endpoint or rotated keys). Issue:
    - Short-lived **Access Token** (5–15 minutes) held in frontend memory (never `localStorage`, to mitigate XSS).
    - Long-lived **Rotating Refresh Token** stored in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth/refresh`, backed by a DB `refresh_tokens` table with **token-family reuse detection** (revoking all tokens in a family if a stolen refresh token is replayed).
  - **Option B (Recommended for Enterprise):** Delegate authentication to an external IdP (**Keycloak**, **Auth0**, or **AWS Cognito**) using **OAuth 2.0 Authorization Code Flow + PKCE** from the SPA, leaving Spring Boot purely as a stateless Resource Server validating JWT `scope`/`roles` claims.
- **CORS & Method Security:**
  - Configure explicit `CorsConfigurationSource` allowing only the production frontend origin (e.g., `https://shop.example.com`), `Authorization`/`Content-Type`/`Idempotency-Key` headers, and `allowCredentials(true)` if using refresh-token cookies.
  - Enable `@EnableMethodSecurity` and annotate service/controller methods with `@PreAuthorize("hasRole('ADMIN')")` or ownership checks.

### 4.3 Resiliency & Fault Tolerance (Rate Limiting, Circuit Breakers, Retries, Idempotency)
- **Distributed Rate Limiting (Bucket4j + Redis + Nginx Edge):**
  - **Application layer:** Add **Bucket4j** backed by **Redis** (so limits are shared across multiple app replicas):
    - Strict IP/account limits on `POST /api/v1/auth/login` and `/register` (e.g., 5–10 req/min) to stop credential stuffing and account enumeration.
    - Per-user limits on `POST /api/v1/cart/checkout` (e.g., 10 req/min) and catalog search (e.g., 60 req/min).
    - Return `429 Too Many Requests` with `Retry-After` and `X-RateLimit-Remaining` headers.
  - **Edge layer:** Enforce coarse-grained `limit_req_zone` in Nginx to drop volumetric floods before they reach the JVM.
- **Circuit Breakers, Retries, Timeouts & Bulkheads (Resilience4j):**
  - Wrap every external integration (Payment Gateway, Email/Notification service, FX Rate provider, Kafka/Redis fallbacks) with `resilience4j-spring-boot3`:
    - **Circuit Breaker:** Sliding window (e.g., 50% failure rate over 20 calls) → `OPEN` for 30s → `HALF_OPEN` probe, preventing thread/virtual-thread exhaustion when a downstream dependency hangs.
    - **TimeLimiter & Connect/Read Timeouts:** Never rely on infinite HTTP client defaults; bound external calls (e.g., 2–3s).
    - **Retry:** Exponential backoff with jitter **only on idempotent reads or transient 5xx/network errors** (never retry non-idempotent POSTs blindly).
    - **Bulkhead:** Cap concurrent calls to slow third-party APIs so they cannot starve DB connection pools (HikariCP).
    - **Graceful Degradation:** E.g., if an FX rate service circuit opens, fall back to cached rates in Redis with a staleness threshold; if email notifications fail, enqueue to a Kafka retry topic.
- **Checkout Idempotency:**
  - Require an `Idempotency-Key` UUID header on `POST /api/v1/cart/checkout` and `POST /api/v1/orders/{id}/actions/{action}`, stored in PostgreSQL/Redis with the request hash and cached response so network retries never double-charge or double-create orders.

### 4.4 Complete Cloud Deployment Architecture (Containers, Nginx, Managed DB & Real DNS)

```mermaid
flowchart LR
    User["Browser / Mobile Client"] -->|HTTPS 443| DNS["Real DNS & WAF (Cloudflare / Route 53)"]
    DNS -->|TLS 1.3| Nginx["Nginx Reverse Proxy (TLS Termination, Rate Limit, Security Headers)"]
    Nginx -->|"/* (Static SPA)"| FE["Frontend Container / CDN"]
    Nginx -->|"/api/v1/* & /actuator/health"| App1["Spring Boot App Replica 1 (Jib Distroless)"]
    Nginx -->|"/api/v1/* & /actuator/health"| App2["Spring Boot App Replica 2 (Jib Distroless)"]
    App1 -->|SSL + HikariCP| DB[("Managed Cloud PostgreSQL (Private VPC)")]
    App2 -->|SSL + HikariCP| DB
    App1 --> Redis[("Managed Redis (Rate Limits, Cache)")]
    App2 --> Redis
    App1 -->|Outbox / Producer| Kafka["Managed Kafka (MSK / Confluent)"]
    App2 -->|Outbox / Producer| Kafka
    Kafka --> Consumers["Audit & Notification Consumers"]
```

- **Containerization Hardening (Google Jib in `build.gradle`):**
  - Switch to a non-root **Distroless** base image (`gcr.io/distroless/java25-debian12:nonroot`), use immutable versioned tags (e.g., `1.0.0-${gitSha}`, never `:latest`), and set container-aware JVM flags (`-XX:MaxRAMPercentage=75.0`, `-XX:+ExitOnOutOfMemoryError`).
  - Exclude `spring-boot-h2console` from production artifacts and add `spring-boot-starter-actuator` exposing `/actuator/health/liveness` and `/actuator/health/readiness` (kept internal, not exposed publicly through Nginx).
- **Reverse Proxy (Nginx):**
  - **TLS Termination:** Terminate TLS 1.2/1.3 at Nginx (or Cloud Load Balancer) using **Let's Encrypt (Certbot)** or **Cloudflare Origin Certificates**, with automatic HTTP `80` → HTTPS `443` `301` redirect.
  - **Proxy Headers:** Pass `X-Forwarded-For`, `X-Forwarded-Proto`, and `X-Forwarded-Host`, and set `server.forward-headers-strategy=framework` in Spring Boot `application-prod.yml`.
  - **Security & Performance Headers:** Configure `Strict-Transport-Security` (HSTS), `Content-Security-Policy`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, gzip/brotli compression, `client_max_body_size`, and upstream health-checked load balancing across app replicas.
- **Separate Managed Cloud Database:**
  - Deploy PostgreSQL as a separate managed service (**AWS RDS**, **GCP Cloud SQL**, **Azure Database for PostgreSQL**, or **Neon**) inside a **private VPC subnet** with security groups allowing traffic **only** from the application security group/CIDR (port `5432` never exposed to the public internet).
  - Enforce encrypted connections (`?sslmode=require`), tune HikariCP (`maximum-pool-size`, `connection-timeout`, `leak-detection-threshold`), enable automated daily snapshots + **Point-in-Time Recovery (PITR)**, and inject DB credentials via **Cloud Secrets Manager / Vault** (never committed in `docker-compose.yml` or `application-*.yml`).
  - Run Liquibase migrations using the **expand-and-contract** pattern (or as a dedicated pre-deploy Kubernetes/ECS init job) so rolling multi-replica deployments never clash on schema locks.
- **Real DNS & Domain Setup:**
  - Register a custom domain and configure **Cloudflare** or **AWS Route 53**:
    - `A` / `AAAA` (or `ALIAS`/`CNAME`) records for `shop.example.com` (frontend) and `api.example.com` (Nginx/LB).
    - **CAA** record restricting certificate issuance to Let's Encrypt / your cloud CA.
    - **SPF**, **DKIM**, and **DMARC** TXT records if sending transactional order emails.
    - Enable CDN caching for static frontend assets and WAF/DDoS protection at the DNS edge.

### 4.5 Additional High-Value Extensions
- **Observability Stack:** Add **Spring Boot Actuator + Micrometer + OpenTelemetry** exporting metrics to **Prometheus + Grafana** (JVM, HikariCP, HTTP latency p95/p99, checkout conversion/error rates), structured JSON logs with `traceId`/`spanId` to **Grafana Loki / ELK**, and distributed traces to **Tempo / Jaeger**.
- **Real Payment Gateway Integration:** Replace the simulated `payNow` toggle in `CheckoutFacade.markOrderPaidAtCheckout` with **Stripe PaymentIntents** (or Adyen), using signed webhooks (`PAID` / `PAYMENT_FAILED`) and `Idempotency-Key`s.
- **Distributed Caching (Redis):** Cache hot read paths (product catalog pages, active promotions, `cartCount`) with explicit TTLs and event-driven invalidation on admin edits or checkouts.
- **Multi-Currency Activation:** Leverage the existing `Money` + `CurrencyCode` (`RON`, `EUR`) foundation by adding an FX rate table/provider, recording the applied exchange rate snapshot on `CustomerOrder`, and scoping `ProductSpecification.hasPriceBetween` by currency.
- **Automated CI/CD Pipeline:** GitHub Actions workflow running `./gradlew clean test` (with **Testcontainers** PostgreSQL), OWASP Dependency-Check / Trivy container vulnerability scanning, Jib image build & push to GHCR/ECR, and automated staging/production rollout.

---

### 4.6 Suggested Phased Roadmap (Phases 9–13)

| Phase | Focus | Key Deliverables |
|---|---|---|
| **Phase 9** | **Security, Concurrency & API Hardening** *(Quick Wins)* | Split stateless `/api/**` `SecurityFilterChain`, add `@RestControllerAdvice` (`ProblemDetail`), add `CustomerOrder.@Version` + atomic `CANCEL` stock restoration, fix `OrderNumber`/TOCTOU races, add pagination, gate demo seeds/H2 behind `dev,demo` contexts, add Testcontainers Postgres + REST error tests. |
| **Phase 10** | **Event-Driven Architecture & Observability** | Transactional Outbox + Apache Kafka (`orders`, `inventory`, `audit` topics), async idempotent consumers + DLTs, Actuator + Prometheus/Grafana + OpenTelemetry tracing. |
| **Phase 11** | **Decoupled Frontend & JWT Auth** | `/api/v1/**` + `springdoc-openapi`, OAuth2 Resource Server JWT + rotating refresh tokens (or Keycloak PKCE), CORS, React/Vue/Angular SPA. |
| **Phase 12** | **Resiliency & Real Payments** | Bucket4j + Redis distributed rate limiting, Resilience4j circuit breakers/retries/timeouts, `Idempotency-Key` checkout protection, Stripe PaymentIntents + webhooks. |
| **Phase 13** | **Production Cloud Deployment** | Distroless Jib image, Nginx reverse proxy with TLS 1.3 & security headers, Managed Cloud PostgreSQL in private VPC, Managed Redis/Kafka, Real DNS + WAF + CI/CD. |
