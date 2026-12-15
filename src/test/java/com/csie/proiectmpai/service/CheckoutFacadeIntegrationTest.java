package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.form.CheckoutForm;
import com.csie.proiectmpai.repository.CartItemRepository;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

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

    private Product book;
    private Product headphones;
    private Product ssd;

    @BeforeEach
    void setUp() {
        cartItemRepository.deleteAll();
        book = productRepository.findBySkuIgnoreCase("BOOK-001").orElseThrow();
        headphones = productRepository.findBySkuIgnoreCase("ELEC-001").orElseThrow();
        ssd = productRepository.findBySkuIgnoreCase("ELEC-003").orElseThrow();

        book.setStockQuantity(15);
        headphones.setStockQuantity(8);
        ssd.setStockQuantity(4);
        productRepository.saveAll(List.of(book, headphones, ssd));
    }

    @Test
    void placeOrderAppliesStackedPromotionsDecrementsStockClearsCartAndPersistsAudit() {
        cartService.addToCart(book.getId(), 3);
        cartService.addToCart(headphones.getId(), 1);

        CheckoutForm form = CheckoutForm.builder()
                .customerName("  Andrei Popescu  ")
                .customerEmail("andrei.test@example.com")
                .shippingAddress("Str. Dorobanti nr. 15")
                .build();

        OrderDto created = checkoutFacade.placeOrder(form);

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
        cartService.addToCart(ssd.getId(), 1);

        OrderDto created = checkoutFacade.placeOrder(CheckoutForm.builder()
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

        assertThatThrownBy(() -> checkoutFacade.placeOrder(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> checkoutFacade.placeOrder(validForm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty cart");

        cartService.addToCart(ssd.getId(), 4);
        ssd.setStockQuantity(2);
        productRepository.save(ssd);

        long ordersBefore = customerOrderRepository.count();

        assertThatThrownBy(() -> checkoutFacade.placeOrder(validForm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient stock");

        assertThat(customerOrderRepository.count()).isEqualTo(ordersBefore);
        assertThat(productRepository.findById(ssd.getId()).orElseThrow().getStockQuantity()).isEqualTo(2);
        assertThat(cartItemRepository.getTotalQuantity()).isEqualTo(4);
    }

    @Test
    void placeOrderWithPayNowTransitionsToPaidAndRecordsBothAuditEvents() {
        cartService.addToCart(book.getId(), 2);

        OrderDto created = checkoutFacade.placeOrder(CheckoutForm.builder()
                .customerName("Elena Radu")
                .customerEmail("elena@example.com")
                .shippingAddress("Str. Aviatorilor nr. 20")
                .payNow(true)
                .build());

        assertThat(created.getOrderStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(created.getAllowedActions()).containsExactly(OrderAction.SHIP, OrderAction.CANCEL);
        assertThat(cartItemRepository.findAll()).isEmpty();
        assertThat(productRepository.findById(book.getId()).orElseThrow().getStockQuantity()).isEqualTo(13);

        List<AuditEventDto> events = auditService.getEventsForOrder(created.getOrderNumber());
        assertThat(events).extracting(AuditEventDto::getEventType)
                .containsExactlyInAnyOrder(AuditEventType.ORDER_CREATED, AuditEventType.ORDER_STATUS_CHANGED);
    }
}
