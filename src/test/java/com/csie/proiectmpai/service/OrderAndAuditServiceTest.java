package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.OrderItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.AuditEventRepository;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.service.observer.OrderEventPublisher;
import com.csie.proiectmpai.service.state.CancelledOrderState;
import com.csie.proiectmpai.service.state.DeliveredOrderState;
import com.csie.proiectmpai.service.state.InvalidOrderStateTransitionException;
import com.csie.proiectmpai.service.state.NewOrderState;
import com.csie.proiectmpai.service.state.OrderStateResolver;
import com.csie.proiectmpai.service.state.PaidOrderState;
import com.csie.proiectmpai.service.state.ShippedOrderState;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderAndAuditServiceTest {

    @Mock
    private CustomerOrderRepository customerOrderRepository;

    @Mock
    private OrderEventPublisher orderEventPublisher;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private AuditEventRepository auditEventRepository;

    private OrderService orderService;
    private AuditService auditService;

    @BeforeEach
    void setUp() {
        OrderStateResolver resolver = new OrderStateResolver(List.of(
                new NewOrderState(),
                new PaidOrderState(),
                new ShippedOrderState(),
                new DeliveredOrderState(),
                new CancelledOrderState()
        ));
        MpaiShopMapper mapper = new MpaiShopMapper();
        orderService = new OrderService(
                customerOrderRepository, resolver, orderEventPublisher, mapper, productRepository);
        auditService = new AuditService(auditEventRepository, mapper);
    }

    @Test
    void applyActionPayTransitionsNewToPaidAndPublishesEvent() {
        CustomerOrder order = CustomerOrder.builder()
                .id(1L)
                .orderNumber("ORD-100")
                .customerName("Andrei")
                .customerEmail("andrei@example.com")
                .shippingAddress("Bucuresti")
                .status(OrderStatus.NEW)
                .subtotal(Money.ofRon(new BigDecimal("100.00")))
                .totalDiscount(Money.zeroRon())
                .finalTotal(Money.ofRon(new BigDecimal("100.00")))
                .build();

        when(customerOrderRepository.findWithItemsById(1L)).thenReturn(Optional.of(order));
        when(customerOrderRepository.save(any(CustomerOrder.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderDto result = orderService.applyAction(1L, OrderAction.PAY, 1L, UserRole.ADMIN);

        assertThat(result.getOrderStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(result.getAllowedActions()).containsExactly(OrderAction.SHIP, OrderAction.CANCEL);
        verifyNoInteractions(productRepository);

        ArgumentCaptor<OrderEvent> eventCaptor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(orderEventPublisher).publish(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventType()).isEqualTo(AuditEventType.ORDER_STATUS_CHANGED);
        assertThat(eventCaptor.getValue().getPreviousStatus()).isEqualTo(OrderStatus.NEW);
        assertThat(eventCaptor.getValue().getNewStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void applyActionCancelRestoresStockSkipsDeletedProductsAndPublishesCancelledEvent() {
        CustomerOrder order = CustomerOrder.builder()
                .id(2L)
                .orderNumber("ORD-200")
                .customerName("Maria")
                .customerEmail("maria@example.com")
                .shippingAddress("Cluj")
                .status(OrderStatus.PAID)
                .subtotal(Money.ofRon(new BigDecimal("200.00")))
                .totalDiscount(Money.zeroRon())
                .finalTotal(Money.ofRon(new BigDecimal("200.00")))
                .build();

        order.addItem(OrderItem.builder()
                .productId(10L)
                .productName("Existing Book")
                .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                .quantity(2)
                .lineTotal(Money.ofRon(new BigDecimal("200.00")))
                .build());
        order.addItem(OrderItem.builder()
                .productId(99L)
                .productName("Deleted Product")
                .unitPrice(Money.ofRon(new BigDecimal("50.00")))
                .quantity(1)
                .lineTotal(Money.ofRon(new BigDecimal("50.00")))
                .build());

        Product existingProduct = Product.builder().id(10L).stockQuantity(5).build();
        when(customerOrderRepository.findWithItemsById(2L)).thenReturn(Optional.of(order));
        when(customerOrderRepository.save(any(CustomerOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.findAllById(any())).thenReturn(List.of(existingProduct));

        OrderDto result = orderService.applyAction(2L, OrderAction.CANCEL, 1L, UserRole.ADMIN);

        assertThat(result.getOrderStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(result.getAllowedActions()).isEmpty();
        assertThat(existingProduct.getStockQuantity()).isEqualTo(7);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> idsCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(productRepository).findAllById(idsCaptor.capture());
        assertThat(idsCaptor.getValue()).containsExactlyInAnyOrder(10L, 99L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<Product>> savedProductsCaptor = ArgumentCaptor.forClass(Iterable.class);
        verify(productRepository).saveAll(savedProductsCaptor.capture());
        assertThat(savedProductsCaptor.getValue()).containsExactly(existingProduct);

        ArgumentCaptor<OrderEvent> eventCaptor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(orderEventPublisher).publish(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventType()).isEqualTo(AuditEventType.ORDER_CANCELLED);
    }

    @Test
    void orderServiceThrowsOnMissingOrderOrIllegalTransition() {
        when(customerOrderRepository.findWithItemsById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> orderService.getOrderById(404L, 1L, UserRole.ADMIN))
                .isInstanceOf(EntityNotFoundException.class);

        when(customerOrderRepository.findByOrderNumber("ORD-MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> orderService.getOrderByOrderNumber("ORD-MISSING", 1L, UserRole.ADMIN))
                .isInstanceOf(EntityNotFoundException.class);

        CustomerOrder delivered = CustomerOrder.builder()
                .id(3L)
                .orderNumber("ORD-300")
                .status(OrderStatus.DELIVERED)
                .build();
        when(customerOrderRepository.findWithItemsById(3L)).thenReturn(Optional.of(delivered));
        assertThatThrownBy(() -> orderService.applyAction(3L, OrderAction.CANCEL, 1L, UserRole.ADMIN))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
    }

    @Test
    void customerOnlySeesOwnOrdersAndCustomerAllowedActions() {
        CustomerOrder paidOrder = CustomerOrder.builder()
                .id(5L)
                .orderNumber("ORD-500")
                .customerName("Andrei")
                .customerEmail("andrei@example.com")
                .shippingAddress("Bucuresti")
                .status(OrderStatus.PAID)
                .subtotal(Money.ofRon(new BigDecimal("100.00")))
                .totalDiscount(Money.zeroRon())
                .finalTotal(Money.ofRon(new BigDecimal("100.00")))
                .build();
        when(customerOrderRepository.findAllByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(paidOrder));

        List<OrderDto> orders = orderService.getAllOrders(10L, UserRole.CUSTOMER);

        assertThat(orders).hasSize(1);
        assertThat(orders.getFirst().getAllowedActions()).containsExactly(OrderAction.CANCEL);
    }

    @Test
    void customerIsDeniedAdminOnlyOrderActionsShipAndDeliver() {
        assertThatThrownBy(() -> orderService.applyAction(1L, OrderAction.SHIP, 10L, UserRole.CUSTOMER))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> orderService.applyAction(1L, OrderAction.DELIVER, 10L, UserRole.CUSTOMER))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(customerOrderRepository);
    }

    @Test
    void customerCannotAccessAnotherUsersOrder() {
        when(customerOrderRepository.findWithItemsByIdAndUserId(1L, 20L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrderById(1L, 20L, UserRole.CUSTOMER))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void auditServiceQueriesAllByOrderAndByTypeIncludingNullFallback() {
        AuditEvent e1 = AuditEvent.builder()
                .id(1L)
                .eventType(AuditEventType.ORDER_CREATED)
                .orderNumber("ORD-100")
                .message("Created")
                .build();
        AuditEvent e2 = AuditEvent.builder()
                .id(2L)
                .eventType(AuditEventType.LOW_STOCK_ALERT)
                .orderNumber("ORD-100")
                .message("Low stock")
                .build();

        when(auditEventRepository.findAllByOrderByCreatedAtDescIdDesc()).thenReturn(List.of(e2, e1));
        when(auditEventRepository.findByOrderNumberOrderByCreatedAtDescIdDesc("ORD-100")).thenReturn(List.of(e2, e1));
        when(auditEventRepository.findByEventTypeOrderByCreatedAtDescIdDesc(AuditEventType.LOW_STOCK_ALERT))
                .thenReturn(List.of(e2));
        when(auditEventRepository.findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc("ORD-100", AuditEventType.LOW_STOCK_ALERT))
            .thenReturn(List.of(e1));

        List<AuditEventDto> all = auditService.getAllEvents();
        assertThat(all).hasSize(2);

        assertThat(auditService.getEventsByType(null)).hasSize(2);
        assertThat(auditService.getEventsForOrder("ORD-100")).hasSize(2);
        assertThat(auditService.getCustomerEventsForOrder("ORD-100"))
                .extracting(AuditEventDto::getEventType)
                .containsExactly(AuditEventType.ORDER_CREATED);
        assertThat(auditService.getEventsByType(AuditEventType.LOW_STOCK_ALERT))
                .extracting(AuditEventDto::getEventType)
                .containsExactly(AuditEventType.LOW_STOCK_ALERT);
    }
}
