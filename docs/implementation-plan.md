# Plan de implementare — Magazin Online cu Promoții Configurabile (MPAI)

## 1. Scopul proiectului

Dezvoltarea unei aplicații enterprise Java 25 / Spring Boot 4.2.0 MVC + Thymeleaf pentru **Tema 3 — Magazin online cu promoții configurabile**, structurată pe cele 4 straturi cerute (`model`, `repository`, `service`, `presentation`), cu stocare JPA + Liquibase, două profiluri Spring (`h2` in-memory și `postgres` în Docker), date de test la pornire și containerizare prin **Google Jib** + **Docker Compose**.

### Decizii de arhitectură și organizare
- **Dimensiunea echipei:** 2 membri ⇒ minim **6 modele de proiectare distincte** (`1 obligatoriu + 3 din C3–C5 + 2`). Planul implementează **7 modele distincte** (marjă de siguranță și acoperire echilibrată creațional / structural / comportamental).
- **Fără Spring Security:** navigare simplă Client / Admin în interfața Thymeleaf pentru testare rapidă la prezentare.
- **Lombok & Clase Java (fără `record`):**
  - Entități JPA (`model.entity`): `@Getter`, `@Setter`, `@Builder` *(cu `@Builder.Default` pe colecții)*, `@NoArgsConstructor`, `@AllArgsConstructor`, `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` pe `id` și `@ToString(exclude = ...)` pe relații — **fără `@Data`** pe entități.
  - DTO-uri & formulare (`model.dto`): clase Java cu `@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor` — fără `record`.
- **Stil de lucru:** Human-in-the-loop în **6 etape incrementale (vertical slices E2E)** — după modele/entități, fiecare flow funcțional (Catalog, Coș & Promoții, Checkout & Comenzi, Admin) este implementat cap-coadă (repository, design patterns, service, controller, UI minimal + teste) pentru feedback rapid pe arhitectură. Etapa 1 este deja finalizată.

---

## 2. Cele 7 modele de proiectare distincte

| # | Model | Categorie | Pachet / Locație | Rol concret în aplicație |
|---|---|---|---|---|
| 1 | **Specification** | **Obligatoriu** | `service.specification` | Filtrare compozabilă a catalogului (`and`/`or`/`not`: categorie, interval preț, cuvânt cheie, doar în stoc) + evaluarea eligibilității promoțiilor pe coș/produs |
| 2 | **Builder** | Creațional | `model.entity`, `model.dto`, `service.EntityDtoMapper` | Construcție fluentă a obiectelor complexe (`CustomerOrder`, `CartSummaryDto` etc.) și mapare Entitate ↔ DTO prin `@Builder` (Lombok) |
| 3 | **Factory Method** | Creațional | `service.promotion.factory` | Instanțierea decoratorului concret de promoție (`Percentage`, `BuyTwoGetOne`, `Threshold`) pe baza entității `Promotion` salvate în DB |
| 4 | **Decorator** | Structural | `service.promotion` | Combinarea / stivuirea mai multor promoții active peste calculul prețului coșului (`BaseCartPricing`), cu breakdown-ul fiecărei reduceri |
| 5 | **Facade** | Structural | `service.CheckoutFacade` | Orchestrarea tranzacțională a plasării comenzii (validare stoc → calcul promoții → creare comandă → scădere stoc → golire coș → notificări) |
| 6 | **State** | Comportamental | `service.state` | Ciclul de viață al comenzii (`NEW` → `PAID` → `SHIPPED` → `DELIVERED` / `CANCELLED`), controlând tranzițiile valide și acțiunile afișate în UI |
| 7 | **Observer** | Comportamental | `service.observer` | Publicarea evenimentelor de comandă (`OrderEventPublisher`) către observatori concreți (`AuditLogOrderObserver` — salvează evenimentul în tabela `audit_events` prin `AuditEventRepository`, și `LowStockAlertObserver` — alertă automată `LOW_STOCK_ALERT` când `stockQuantity <= 3`) |

---

## 3. Arhitectura aplicației & Structura pachetelor (`com.csie.proiectmpai`)

```text
com.csie.proiectmpai
├── model                          # Domeniu (doar clase + enum-uri, FĂRĂ records)
│   ├── entity                     # Entități JPA (@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor, FĂRĂ @Data)
│   │   ├── Product.java
│   │   ├── Promotion.java
│   │   ├── CartItem.java
│   │   ├── CustomerOrder.java
│   │   ├── OrderItem.java
│   │   └── AuditEvent.java
│   ├── dto                        # Toate DTO-urile (frontend, formulare cu @Valid, pricing, events) — @Data @Builder @NoArgsConstructor @AllArgsConstructor
│   │   ├── ProductDto.java, PromotionDto.java, CartItemDto.java, CartSummaryDto.java
│   │   ├── AppliedDiscountDto.java, OrderDto.java, OrderItemDto.java, AuditEventDto.java
│   │   ├── CatalogFilterForm.java, CheckoutForm.java, ProductForm.java, PromotionForm.java
│   │   └── PricingLineItem.java, PricingContext.java, PricingBreakdown.java, OrderEvent.java
│   └── enums                      # ProductCategory, PromotionType, OrderStatus, OrderAction, AuditEventType
├── repository                     # Acces la date (Spring Data JPA)
│   ├── ProductRepository.java
│   ├── PromotionRepository.java
│   ├── CartItemRepository.java
│   ├── CustomerOrderRepository.java
│   └── AuditEventRepository.java
├── service                        # Logică de business + toate design pattern-urile cu logică
│   ├── specification              # [Obligatoriu] Specification<T> (and/or/not/alwaysTrue) + specificații catalog & eligibilitate promoții
│   ├── promotion                  # [Structural] Decorator (CartPricing, BaseCartPricing, PromotionDecorator, 3 decoratori concreți)
│   │   └── factory                # [Creațional] Factory Method (PromotionDecoratorFactory + 3 fabrici concrete + PromotionFactoryProvider)
│   ├── state                      # [Comportamental] State (OrderState + 5 stări concrete + OrderStateResolver + InvalidOrderStateTransitionException)
│   ├── observer                   # [Comportamental] Observer (OrderObserver, OrderEventPublisher, AuditLogOrderObserver, LowStockAlertObserver)
│   ├── CheckoutFacade.java        # [Structural] Facade (orchestrare tranzacțională plasare comandă)
│   ├── EntityDtoMapper.java       # Mapare Entitate ↔ DTO folosind @Builder (Lombok)
│   ├── ProductService.java
│   ├── PromotionService.java
│   ├── CartService.java
│   ├── OrderService.java
│   ├── AuditService.java
│   └── DemoOrderSeeder.java
└── presentation                   # Prezentare (Spring MVC + Thymeleaf, fără DTO-uri aici)
    ├── controller                 # CatalogController, CartController, OrderController, AdminController
    └── advice                     # GlobalModelAttributes, GlobalExceptionHandler
```

### Interfață Web (Thymeleaf + CSS offline)
- `src/main/resources/templates/fragments/layout.html` — antet, navigare Client / Admin, badge articole în coș, flash messages, footer.
- `src/main/resources/templates/catalog.html` — filtre compozabile (`Specification`), grilă produse, badge-uri promoții active.
- `src/main/resources/templates/cart.html` — coș interactiv, breakdown live al promoțiilor stivuite cu `Decorator`, formular checkout.
- `src/main/resources/templates/orders.html` & `order-detail.html` — listă comenzi + acțiuni dinamice permise de `State`.
- `src/main/resources/templates/admin/products.html`, `admin/promotions.html` & `admin/audit.html` — administrare produse, promoții configurabile și jurnal de evenimente de audit / alerte stoc redus.
- `src/main/resources/static/css/styles.css` — styling curat, responsiv, 100% offline.

---

## 4. Flow-ul de promoții configurabile

### A. Structura unei promoții (`Promotion`)
Fiecare promoție configurată din DB / Admin conține:
- `name`, `description`
- `type` (`PromotionType`): `PERCENTAGE`, `BUY_TWO_GET_ONE`, `THRESHOLD`
- `targetCategory` (`ProductCategory`, opțional — `null` înseamnă întregul coș)
- `discountValue` (`BigDecimal` — procent ex. `15.00`, sau sumă fixă ex. `50.00` RON la `THRESHOLD`; nefolosit la `BUY_TWO_GET_ONE`)
- `minOrderAmount` (`BigDecimal`, opțional — prag minim al coșului, ex. `300.00` RON)
- `priority` (`Integer` — ordinea de evaluare și aplicare: `0`, `1`, `2`, `3`...)
- `isBundlePromotion` (`boolean` — `true` dacă se poate stivui cu alte promoții, `false` dacă este promoție exclusivă)
- `active` (`boolean` — activare/dezactivare instant din Admin)

### B. Colaborarea pattern-urilor la calculul coșului
```text
Promoții active din DB (sortate crescător după priority)
        │
        ▼  1. Specification (Obligatoriu)
Filtrare eligibilitate pe PricingContext
(PromotionActiveSpecification AND Category/MinSubtotal Specifications)
        │
        ▼  2. Factory Method (Creațional)
PromotionFactoryProvider → alege fabrica după PromotionType
și creează decoratorul concret
        │
        ▼  3. Decorator (Structural)
Înfășurare succesivă peste BaseCartPricing:
ThresholdDecorator( PercentageDecorator( BuyTwoGetOneDecorator( BaseCartPricing ) ) )
        │
        ▼
PricingBreakdown (subtotal, lista reducerilor aplicate, totalDiscount, finalTotal)
```

### C. Regula pentru `isBundlePromotion` (Varianta 1 — strict pe prioritate)
- Promoțiile active eligibile se parcurg în ordinea crescătoare a `priority`.
- Promoțiile cu `isBundlePromotion = true` se stivuiesc succesiv cu `Decorator`, fiecare calculându-și reducerea pe baza totalului curent și adăugând o intrare `AppliedDiscountDto` în `PricingBreakdown` (fără a coborî totalul sub `0.00`).
- Când se întâlnește o promoție exclusivă (`isBundlePromotion = false`):
  - Dacă este **prima promoție eligibilă** (nu s-au aplicat încă alte promoții înaintea ei), se aplică **doar ea** și lanțul se oprește.
  - Dacă s-au aplicat deja promoții bundle înaintea ei, promoția exclusivă **se ignoră**.

### D. Exemplu concret cu cifre
Coș cu:
- 3 × *Clean Code* (`BOOKS`) × 100.00 RON = **300.00 RON**
- 1 × *Căști Wireless ANC* (`ELECTRONICS`) × 200.00 RON = **200.00 RON**
- **Subtotal (`BaseCartPricing`)**: **500.00 RON**

Promoții active (`isBundlePromotion = true`), evaluate după `priority`:
1. `priority = 1` — **2+1 Gratis la Cărți** (`BuyTwoGetOneDecorator`): 3 bucăți din același titlu ⇒ 1 gratuită ⇒ **-100.00 RON** *(total rămas: 400.00 RON)*
2. `priority = 2` — **Reducere 15% Electronice** (`PercentageDiscountDecorator`): 15% × 200.00 RON ⇒ **-30.00 RON** *(total rămas: 370.00 RON)*
3. `priority = 3` — **50 RON reducere la coș >= 300 RON** (`ThresholdDiscountDecorator`): 370.00 ≥ 300.00 ⇒ **-50.00 RON** *(total rămas: 320.00 RON)*

Rezultat final: **Total reduceri = -180.00 RON**, **Total de plată = 320.00 RON**.

---

## 5. Infrastructură & Configurare tehnică (Starea curentă)

- **`build.gradle`**: Spring Boot `4.2.0`, Java `25`, Gradle `9.9.3`, plugin Google Jib `3.5.5` (`jibDockerBuild { targetImage="andreihammer/${project.name}" }`), `spring-boot-starter-validation`, `spring-boot-h2console`, Lombok, `com.fasterxml:classmate:1.8.0@jar` (fix pentru importul Gradle în IntelliJ), drivere H2 + PostgreSQL.
- **Profiluri Spring**:
  - `src/main/resources/application.yml` — profil implicit `h2`, `open-in-view: false`, `hibernate.ddl-auto: validate`, virtual threads activate, Liquibase activat.
  - `src/main/resources/application-h2.yml` — H2 in-memory cu `MODE=PostgreSQL` și consolă la `/h2-console`.
  - `src/main/resources/application-postgres.yml` — PostgreSQL configurabil prin `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD`.
- **Liquibase**:
  - `src/main/resources/db/changelog/db.changelog-master.yaml`
  - `src/main/resources/db/changelog/changes/001-create-schema.yaml` — cele 6 tabele: `products`, `promotions`, `cart_items`, `customer_orders`, `order_items`, `audit_events`.
  - `src/main/resources/db/changelog/changes/002-seed-catalog-and-promotions.yaml` — 10 produse pe 4 categorii (`BOOKS`, `ELECTRONICS`, `HOME`, `ACCESSORIES`), 5 promoții (4 cu `is_bundle_promotion = true`, 1 exclusivă cu `is_bundle_promotion = false`) și 1 eveniment inițial în `audit_events` (`SYSTEM_INIT`).
- **Docker Compose (`docker/docker-compose.yml`)**: profiluri `postgres` și `h2`:
  - Build imagine locală: `.\gradlew.bat jibDockerBuild`
  - Doar PostgreSQL în Docker (pentru rulare aplicație din IDE cu profil `postgres`): `docker compose -f docker/docker-compose.yml --profile postgres up -d postgres`
  - Stack complet Postgres: `docker compose -f docker/docker-compose.yml --profile postgres up`
  - Stack H2: `docker compose -f docker/docker-compose.yml --profile h2 up`

---

## 6. Planul de implementare în 6 etape (Vertical Slices E2E — Human-in-the-loop)

- [x] **Etapa 1 — Infrastructură, Profiluri Spring (H2 / PostgreSQL), Liquibase & Docker Compose** *(Finalizată)*
- [ ] **Etapa 2 — `model` (Entități JPA, Enum-uri, DTO-uri de bază & `EntityDtoMapper` cu `Builder`)**
  - Enum-uri (`model.enums`), Entități JPA (`model.entity`), DTO-urile și formularele de bază (`model.dto`), `EntityDtoMapper` (`Builder`).
  - Verificare că `hibernate.ddl-auto: validate` trece pe schema Liquibase (toate cele 6 tabele).
- [ ] **Etapa 3 — Flow E2E 1: Catalog (`Specification` + `Builder`)**
  - `ProductRepository`, `service.specification` (`Specification<T>` + specificațiile de catalog: categorie, interval preț, cuvânt cheie, doar în stoc), `ProductService`, `CatalogController` (`GET /`, `GET /catalog`).
  - UI minimal funcțional (`fragments/layout.html`, `catalog.html`, `styles.css` minimal) + teste (`SpecificationTest`, `BuilderMappingTest`, test MVC pe `/catalog`).
- [ ] **Etapa 4 — Flow E2E 2: Coș & Motorul de Promoții (`Specification` + `Factory Method` + `Decorator`)**
  - `CartItemRepository`, `PromotionRepository`, specificațiile de eligibilitate promoții (`PromotionActiveSpecification`, `CartMinSubtotalSpecification`, `CartContainsCategorySpecification`).
  - `service.promotion.factory` (`Factory Method`) și `service.promotion` (`Decorator`, cu regula `isBundlePromotion` pe prioritate), `PromotionService`, `CartService`, `CartController` (`/cart`, `/cart/add`, `/cart/update`, `/cart/remove`, `/cart/clear`).
  - UI `cart.html` cu breakdown live al reducerilor + `PromotionDecoratorAndFactoryTest` + test integrare coș.
- [ ] **Etapa 5 — Flow E2E 3: Checkout, Comenzi & Audit (`Facade` + `State` + `Observer`)**
  - `CustomerOrderRepository`, `AuditEventRepository`, `service.state` (`OrderState` + cele 5 stări + `OrderStateResolver`), `service.observer` (`OrderEventPublisher`, `AuditLogOrderObserver`, `LowStockAlertObserver`).
  - `CheckoutFacade` (`Facade`), `OrderService`, `AuditService`, `DemoOrderSeeder`, `OrderController` (`/orders`, `/orders/{id}`, `/orders/{id}/action`) + `POST /cart/checkout`.
  - UI `orders.html` & `order-detail.html` + `OrderStateTest`, `OrderObserverTest`, `CheckoutFacadeIntegrationTest`.
- [ ] **Etapa 6 — Flow E2E 4: Panou Admin, Tratare Excepții & Finisare**
  - `AdminController` (`/admin/products`, `/admin/promotions`, `/admin/audit`), `GlobalModelAttributes`, `GlobalExceptionHandler`.
  - UI `admin/products.html`, `admin/promotions.html`, `admin/audit.html`, finisare `styles.css` offline + `WebMvcFlowIntegrationTest` + verificare end-to-end pe H2 și PostgreSQL/Docker + Jib.

---

## 7. Plan de verificare

### Teste unitare (per design pattern)
1. `SpecificationTest` — compunerea `and`/`or`/`not` pentru produse și reguli de eligibilitate promoții.
2. `PromotionDecoratorAndFactoryTest` — calcul corect pentru `Percentage`, `BuyTwoGetOne` (`2+1 gratis`), `Threshold`, combinarea promoțiilor bundle după `priority` și comportamentul `isBundlePromotion = false` (Varianta 1 — prioritate).
3. `OrderStateTest` — tranzițiile valide (`NEW → PAID → SHIPPED → DELIVERED`, `NEW/PAID → CANCELLED`) și aruncarea `InvalidOrderStateTransitionException` pe tranziții ilegale.
4. `OrderObserverTest` — notificarea observatorilor (`AuditLogOrderObserver`, `LowStockAlertObserver` când stocul scade ≤ 3).
5. `BuilderMappingTest` — construcția fluentă cu `@Builder` și maparea Entitate ↔ DTO în `EntityDtoMapper`.

### Teste de integrare & verificare finală
1. `ProiectMpaiApplicationTests` — pornire context Spring pe `h2`, migrări Liquibase și date inițiale.
2. `CheckoutFacadeIntegrationTest` — flux complet end-to-end: coș → promoții combinate → `CheckoutFacade.placeOrder(...)` → stoc scăzut, coș golit, comandă salvată, evenimente `AuditEvent` persistate în DB.
3. `WebMvcFlowIntegrationTest` — verificare `MockMvc` pentru paginile Thymeleaf (`/catalog`, `/cart`, `/orders`, `/admin/products`, `/admin/promotions`, `/admin/audit`) și acțiunile POST.
4. Rulare completă `.\gradlew.bat clean test`, verificare UI în browser pe `h2` și `postgres`, plus validare build Jib & Docker Compose.
