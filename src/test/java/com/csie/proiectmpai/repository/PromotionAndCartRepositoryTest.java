package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.audit.AuditAware;
import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.valueobject.Money;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cartpromorepodb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(AuditAware.class)
class PromotionAndCartRepositoryTest {

    @Autowired
    private PromotionRepository promotionRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    private User persistUser(String username) {
        return userRepository.saveAndFlush(User.builder()
                .username(username)
                .email(username + "@example.com")
                .passwordHash("$2a$10$hashplaceholder")
                .fullName(username + " Full")
                .role(UserRole.CUSTOMER)
                .enabled(true)
                .build());
    }

    @Test
    void promotionRepositoryReturnsSortedAndActivePromotionsWithAuditFields() {
        Promotion p3 = Promotion.builder()
                .name("P3")
                .type(PromotionType.THRESHOLD)
                .discountAmount(Money.ofRon(new BigDecimal("50.00")))
                .minOrderAmount(Money.ofRon(new BigDecimal("300.00")))
                .priority(3)
                .bundlePromotion(true)
                .active(true)
                .build();
        Promotion p1Inactive = Promotion.builder()
                .name("P1 Inactive")
                .type(PromotionType.PERCENTAGE)
                .discountPercentage(new BigDecimal("10.00"))
                .priority(1)
                .bundlePromotion(true)
                .active(false)
                .build();
        Promotion p2 = Promotion.builder()
                .name("P2")
                .type(PromotionType.BUY_TWO_GET_ONE)
                .targetCategory(ProductCategory.BOOKS)
                .priority(2)
                .bundlePromotion(true)
                .active(true)
                .build();

        promotionRepository.saveAllAndFlush(List.of(p3, p1Inactive, p2));

        assertThat(promotionRepository.findAllByOrderByPriorityAsc(PageRequest.of(0, 20)).getContent())
                .extracting(Promotion::getName)
                .containsExactly("P1 Inactive", "P2", "P3");

        assertThat(promotionRepository.findByActiveTrueOrderByPriorityAscIdAsc())
                .extracting(Promotion::getName)
                .containsExactly("P2", "P3");

        assertThat(p2.getCreatedAt()).isNotNull();
        assertThat(p2.getCreatedBy()).isEqualTo("MPAI_DB_AUDITOR");
    }

    @Test
    void cartItemRepositorySupportsLookupEntityGraphTotalQuantityAndAudit() {
        User alice = persistUser("alice");
        assertThat(cartItemRepository.getTotalQuantityByUserId(alice.getId())).isZero();

        Product book = productRepository.saveAndFlush(Product.builder()
                .sku("BOOK-001")
                .name("Clean Code")
                .category(ProductCategory.BOOKS)
                .price(Money.ofRon(new BigDecimal("100.00")))
                .stockQuantity(15)
                .build());
        Product mouse = productRepository.saveAndFlush(Product.builder()
                .sku("ACC-002")
                .name("Mouse")
                .category(ProductCategory.ACCESSORIES)
                .price(Money.ofRon(new BigDecimal("180.00")))
                .stockQuantity(5)
                .build());

        CartItem first = cartItemRepository.saveAndFlush(
                CartItem.builder().user(alice).product(book).quantity(3).build());
        cartItemRepository.saveAndFlush(
                CartItem.builder().user(alice).product(mouse).quantity(2).build());

        Optional<CartItem> foundByProduct = cartItemRepository.findByUserIdAndProductId(alice.getId(), book.getId());
        assertThat(foundByProduct).isPresent();
        assertThat(foundByProduct.get().getQuantity()).isEqualTo(3);

        List<CartItem> items = cartItemRepository.findAllByUserIdOrderByIdAsc(alice.getId());
        assertThat(items).hasSize(2);
        assertThat(items.get(0).getProduct().getName()).isEqualTo("Clean Code");
        assertThat(items.get(1).getProduct().getName()).isEqualTo("Mouse");

        assertThat(cartItemRepository.getTotalQuantityByUserId(alice.getId())).isEqualTo(5);
        assertThat(first.getCreatedAt()).isNotNull();
        assertThat(first.getCreatedBy()).isEqualTo("MPAI_DB_AUDITOR");
    }

    @Test
    void cartItemRepositoryFindWithProductByIdEagerlyLoadsProductAndDeleteReturningCountWorks() {
        User alice = persistUser("alicegraph");
        Product product = productRepository.saveAndFlush(Product.builder()
                .sku("GRAPH-001")
                .name("EntityGraph Keyboard")
                .category(ProductCategory.ACCESSORIES)
                .price(Money.ofRon(new BigDecimal("220.00")))
                .stockQuantity(7)
                .build());

        CartItem saved = cartItemRepository.saveAndFlush(
                CartItem.builder().user(alice).product(product).quantity(2).build());
        Long cartItemId = saved.getId();

        entityManager.clear();

        CartItem found = cartItemRepository.findWithProductByIdAndUserId(cartItemId, alice.getId()).orElseThrow();
        assertThat(Persistence.getPersistenceUtil().isLoaded(found, "product")).isTrue();
        assertThat(found.getProduct().getName()).isEqualTo("EntityGraph Keyboard");

        int deletedFirst = cartItemRepository.deleteByIdAndUserIdReturningCount(cartItemId, alice.getId());
        int deletedSecond = cartItemRepository.deleteByIdAndUserIdReturningCount(cartItemId, alice.getId());

        assertThat(deletedFirst).isEqualTo(1);
        assertThat(deletedSecond).isZero();
    }

    @Test
    void cartItemRepositoryIsolatesCartsPerUserAndUserRepositoryLookupsWork() {
        User alice = persistUser("aliceiso");
        User bob = persistUser("bobiso");
        Product sharedProduct = productRepository.saveAndFlush(Product.builder()
                .sku("SHARED-001")
                .name("Shared Product")
                .category(ProductCategory.BOOKS)
                .price(Money.ofRon(new BigDecimal("50.00")))
                .stockQuantity(10)
                .build());

        CartItem aliceItem = cartItemRepository.saveAndFlush(
                CartItem.builder().user(alice).product(sharedProduct).quantity(2).build());
        cartItemRepository.saveAndFlush(
                CartItem.builder().user(bob).product(sharedProduct).quantity(4).build());

        assertThat(cartItemRepository.getTotalQuantityByUserId(alice.getId())).isEqualTo(2);
        assertThat(cartItemRepository.getTotalQuantityByUserId(bob.getId())).isEqualTo(4);
        assertThat(cartItemRepository.findAllByUserIdOrderByIdAsc(alice.getId())).hasSize(1);
        assertThat(cartItemRepository.findAllByUserIdOrderByIdAsc(bob.getId())).hasSize(1);

        // Bob cannot delete Alice's cart item
        assertThat(cartItemRepository.deleteByIdAndUserIdReturningCount(aliceItem.getId(), bob.getId())).isZero();
        assertThat(cartItemRepository.getTotalQuantityByUserId(alice.getId())).isEqualTo(2);

        // Clearing Alice's cart leaves Bob's intact
        cartItemRepository.deleteAllByUserId(alice.getId());
        assertThat(cartItemRepository.getTotalQuantityByUserId(alice.getId())).isZero();
        assertThat(cartItemRepository.getTotalQuantityByUserId(bob.getId())).isEqualTo(4);

        assertThat(userRepository.findByUsername("aliceiso")).isPresent();
        assertThat(userRepository.existsByUsername("bobiso")).isTrue();
        assertThat(userRepository.existsByEmail("bobiso@example.com")).isTrue();
        assertThat(userRepository.existsByUsername("missing")).isFalse();
    }

    @Test
    void auditEventRepositoryFiltersOutLowStockAlertsInSql() {
        auditEventRepository.saveAllAndFlush(List.of(
                AuditEvent.builder()
                        .eventType(AuditEventType.ORDER_CREATED)
                        .orderNumber("ORD-TEST-1")
                        .message("Created")
                        .build(),
                AuditEvent.builder()
                        .eventType(AuditEventType.LOW_STOCK_ALERT)
                        .orderNumber("ORD-TEST-1")
                        .message("Low stock")
                        .build(),
                AuditEvent.builder()
                        .eventType(AuditEventType.ORDER_STATUS_CHANGED)
                        .orderNumber("ORD-TEST-1")
                        .message("Paid")
                        .build()
        ));

        List<AuditEvent> customerEvents = auditEventRepository
                .findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc(
                        "ORD-TEST-1", AuditEventType.LOW_STOCK_ALERT, PageRequest.of(0, 20))
                .getContent();

        assertThat(customerEvents)
                .extracting(AuditEvent::getEventType)
                .containsExactly(AuditEventType.ORDER_STATUS_CHANGED, AuditEventType.ORDER_CREATED);
    }
}
