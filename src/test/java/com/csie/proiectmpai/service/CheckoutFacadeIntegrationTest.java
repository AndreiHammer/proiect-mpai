package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.form.CheckoutForm;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:checkoutfacadedb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH"
})
class CheckoutFacadeIntegrationTest {

    @Autowired
    private CheckoutFacade checkoutFacade;

    @Autowired
    private CartService cartService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CustomerOrderRepository customerOrderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderService orderService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Product book;
    private Product headphones;
    private Product ssd;
    private User andrei;
    private User matei;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        andrei = userRepository.findByUsername("andreiciocan").orElseThrow();
        matei = userRepository.findByUsername("mateiciobanu").orElseThrow();
        book = productRepository.findBySkuIgnoreCase("BOOK-001").orElseThrow();
        headphones = productRepository.findBySkuIgnoreCase("ELEC-001").orElseThrow();
        ssd = productRepository.findBySkuIgnoreCase("ELEC-003").orElseThrow();

        book.setStockQuantity(15);
        headphones.setStockQuantity(8);
        ssd.setStockQuantity(4);
        List<Product> saved = productRepository.saveAll(List.of(book, headphones, ssd));
        book = saved.get(0);
        headphones = saved.get(1);
        ssd = saved.get(2);
    }

    @Test
    void placeOrderAppliesStackedPromotionsDecrementsStockClearsCartAndPersistsAudit() {
        cartService.addToCart(andrei.getId(), book.getId(), 3);
        cartService.addToCart(andrei.getId(), headphones.getId(), 1);

        CheckoutForm form = CheckoutForm.builder()
                .customerName("  Andrei Popescu  ")
                .customerEmail("andrei.test@example.com")
                .shippingAddress("Str. Dorobanti nr. 15")
                .build();

        OrderDto created = checkoutFacade.placeOrder(andrei.getId(), form);

        assertThat(created.getId()).isNotNull();
        assertThat(created.getOrderNumber()).startsWith("ORD-");
        assertThat(created.getCustomerName()).isEqualTo("Andrei Popescu");
        assertThat(created.getOrderStatus()).isEqualTo(OrderStatus.NEW);
        assertThat(created.getAllowedActions()).containsExactly(OrderAction.PAY, OrderAction.CANCEL);
        assertThat(created.getSubtotal().getAmount()).isEqualByComparingTo("500.00");
        assertThat(created.getSubtotal().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(created.getTotalDiscount().getAmount()).isEqualByComparingTo("180.00");
        assertThat(created.getTotalDiscount().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(created.getFinalTotal().getAmount()).isEqualByComparingTo("320.00");
        assertThat(created.getFinalTotal().getCurrency()).isEqualTo(CurrencyCode.RON);
        assertThat(created.getAppliedPromotionsSummary()).contains("2+1 Gratis la Cărți");
        assertThat(created.getItems()).hasSize(2);

        assertThat(cartItemRepository.findAll()).isEmpty();
        assertThat(productRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(12);
        assertThat(productRepository.findById(headphones.getId()).orElseThrow().getStockQuantity()).isEqualTo(7);

        List<AuditEventDto> events = auditService.getEventsForOrder(created.getOrderNumber());
        assertThat(events).extracting(AuditEventDto::getEventType)
                .containsExactly(AuditEventType.ORDER_CREATED);
    }

    @Test
    void placeOrderTriggersLowStockAlertWhenStockDropsToThreeOrBelow() {
        cartService.addToCart(andrei.getId(), ssd.getId(), 1);

        OrderDto created = checkoutFacade.placeOrder(andrei.getId(), CheckoutForm.builder()
                .customerName("Maria Ionescu")
                .customerEmail("maria@example.com")
                .shippingAddress("Cluj-Napoca")
                .build());

        assertThat(productRepository.findById(ssd.getId()).orElseThrow().getStockQuantity()).isEqualTo(3);

        List<AuditEventDto> events = auditService.getEventsForOrder(created.getOrderNumber());
        assertThat(events).extracting(AuditEventDto::getEventType)
                .containsExactlyInAnyOrder(AuditEventType.ORDER_CREATED, AuditEventType.LOW_STOCK_ALERT);
    }

    @Test
    void placeOrderRejectsEmptyCartNullFormAndInsufficientStockWithoutMutatingDb() {
        CheckoutForm validForm = CheckoutForm.builder()
                .customerName("Test User")
                .customerEmail("test@example.com")
                .shippingAddress("Test Address")
                .build();

        assertThatThrownBy(() -> checkoutFacade.placeOrder(andrei.getId(), null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> checkoutFacade.placeOrder(andrei.getId(), validForm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty cart");

        cartService.addToCart(andrei.getId(), ssd.getId(), 4);
        ssd.setStockQuantity(2);
        productRepository.save(ssd);

        long ordersBefore = customerOrderRepository.count();

        assertThatThrownBy(() -> checkoutFacade.placeOrder(andrei.getId(), validForm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient stock");

        assertThat(customerOrderRepository.count()).isEqualTo(ordersBefore);
        assertThat(productRepository.findById(ssd.getId()).orElseThrow().getStockQuantity()).isEqualTo(2);
        assertThat(cartItemRepository.getTotalQuantityByUserId(andrei.getId())).isEqualTo(4);
    }

    @Test
    void placeOrderWithPayNowTransitionsToPaidAndRecordsBothAuditEvents() {
        cartService.addToCart(andrei.getId(), book.getId(), 2);

        OrderDto created = checkoutFacade.placeOrder(andrei.getId(), CheckoutForm.builder()
                .customerName("Elena Radu")
                .customerEmail("elena@example.com")
                .shippingAddress("Str. Aviatorilor nr. 20")
                .payNow(true)
                .build());

        assertThat(created.getOrderStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(created.getAllowedActions()).containsExactly(OrderAction.CANCEL);
        assertThat(cartItemRepository.findAll()).isEmpty();
        assertThat(productRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(13);

        List<AuditEventDto> events = auditService.getEventsForOrder(created.getOrderNumber());
        assertThat(events).extracting(AuditEventDto::getEventType)
                .containsExactlyInAnyOrder(AuditEventType.ORDER_CREATED, AuditEventType.ORDER_STATUS_CHANGED);
    }

    @Test
    void concurrentStockDecrementsBothSucceedWhenStockIsSufficient() throws Exception {
        ssd.setStockQuantity(2);
        ssd = productRepository.saveAndFlush(ssd);
        long initialVersion = ssd.getVersion();

        List<Integer> results = runConcurrentStockDecrements(ssd.getId(), 1, 2);

        assertThat(results).containsExactly(1, 1);
        Product reloaded = productRepository.findById(ssd.getId()).orElseThrow();
        assertThat(reloaded.getStockQuantity()).isZero();
        assertThat(reloaded.getVersion()).isEqualTo(initialVersion + 2);
    }

    @Test
    void concurrentStockDecrementsPreventOversellingWhenStockIsLimited() throws Exception {
        ssd.setStockQuantity(1);
        ssd = productRepository.saveAndFlush(ssd);
        long initialVersion = ssd.getVersion();

        List<Integer> results = runConcurrentStockDecrements(ssd.getId(), 1, 2);

        assertThat(results).containsExactlyInAnyOrder(1, 0);
        Product reloaded = productRepository.findById(ssd.getId()).orElseThrow();
        assertThat(reloaded.getStockQuantity()).isZero();
        assertThat(reloaded.getVersion()).isEqualTo(initialVersion + 1);
    }

    @Test
    void cancelOrderRestoresStockForAllItemsInBatch() {
        cartService.addToCart(andrei.getId(), book.getId(), 3);
        cartService.addToCart(andrei.getId(), headphones.getId(), 2);

        OrderDto created = checkoutFacade.placeOrder(andrei.getId(), CheckoutForm.builder()
                .customerName("Cancel Batch Test")
                .customerEmail("cancel@example.com")
                .shippingAddress("Str. Victoriei nr. 10")
                .build());

        assertThat(productRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(12);
        assertThat(productRepository.findById(headphones.getId()).orElseThrow().getStockQuantity()).isEqualTo(6);

        OrderDto cancelled = orderService.applyAction(created.getId(), OrderAction.CANCEL, andrei.getId(), UserRole.CUSTOMER);

        assertThat(cancelled.getOrderStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(productRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(15);
        assertThat(productRepository.findById(headphones.getId()).orElseThrow().getStockQuantity()).isEqualTo(8);
    }

    @Test
    void placeOrderOnlyClearsPlacingUsersCartAndLinksOrderToUser() {
        cartService.addToCart(andrei.getId(), book.getId(), 1);
        cartService.addToCart(matei.getId(), headphones.getId(), 1);

        OrderDto created = checkoutFacade.placeOrder(andrei.getId(), CheckoutForm.builder()
                .customerName("Andrei Ciocan")
                .customerEmail("andrei.ciocan@example.com")
                .shippingAddress("Str. Dorobanti nr. 15")
                .build());

        assertThat(cartItemRepository.getTotalQuantityByUserId(andrei.getId())).isZero();
        assertThat(cartItemRepository.getTotalQuantityByUserId(matei.getId())).isEqualTo(1);

        CustomerOrder persisted = customerOrderRepository.findWithItemsByIdAndUserId(created.getId(), andrei.getId())
                .orElseThrow();
        assertThat(persisted.getOrderNumber()).isEqualTo(created.getOrderNumber());
        assertThat(customerOrderRepository.findWithItemsByIdAndUserId(created.getId(), matei.getId())).isEmpty();
    }

    private List<Integer> runConcurrentStockDecrements(Long productId, int quantity, int threadCount)
            throws Exception {
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(threadCount)) {
            Callable<Integer> task = () -> {
                readyLatch.countDown();
                assertThat(startLatch.await(5, TimeUnit.SECONDS)).isTrue();
                Integer updated = transactionTemplate.execute(
                        status -> productRepository.decrementStockIfAvailable(productId, quantity));
                return updated == null ? 0 : updated;
            };

            List<Future<Integer>> futures = List.of(executor.submit(task), executor.submit(task));
            assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            return List.of(
                    futures.get(0).get(10, TimeUnit.SECONDS),
                    futures.get(1).get(10, TimeUnit.SECONDS));
        }
    }
}
