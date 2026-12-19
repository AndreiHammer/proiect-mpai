package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.OrderItem;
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
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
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
        when(customerOrderRepository.saveAndFlush(any(CustomerOrder.class))).thenAnswer(inv -> inv.getArgument(0));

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
                .productId(99L)
                .productName("Deleted Product")
                .unitPrice(Money.ofRon(new BigDecimal("50.00")))
                .quantity(1)
                .lineTotal(Money.ofRon(new BigDecimal("50.00")))
                .build());
        order.addItem(OrderItem.builder()
                .productId(10L)
                .productName("Existing Book")
                .unitPrice(Money.ofRon(new BigDecimal("100.00")))
                .quantity(2)
                .lineTotal(Money.ofRon(new BigDecimal("200.00")))
                .build());

        when(customerOrderRepository.findWithItemsById(2L)).thenReturn(Optional.of(order));
        when(customerOrderRepository.saveAndFlush(any(CustomerOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(productRepository.incrementStock(10L, 2)).thenReturn(1);
        when(productRepository.incrementStock(99L, 1)).thenReturn(0);

        OrderDto result = orderService.applyAction(2L, OrderAction.CANCEL, 1L, UserRole.ADMIN);

        assertThat(result.getOrderStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(result.getAllowedActions()).isEmpty();

        ArgumentCaptor<OrderEvent> eventCaptor = ArgumentCaptor.forClass(OrderEvent.class);
        InOrder inOrder = inOrder(customerOrderRepository, productRepository, orderEventPublisher);
        inOrder.verify(customerOrderRepository).saveAndFlush(order);
        inOrder.verify(productRepository).incrementStock(10L, 2);
        inOrder.verify(productRepository).incrementStock(99L, 1);
        inOrder.verify(orderEventPublisher).publish(eventCaptor.capture());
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
        when(customerOrderRepository.findOrderIdsPageByUserId(eq(10L), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(5L), inv.getArgument(1), 1));
        when(customerOrderRepository.findWithItemsByIdIn(List.of(5L))).thenReturn(List.of(paidOrder));

        List<OrderDto> orders = orderService.getAllOrders(10L, UserRole.CUSTOMER, PageRequest.of(0, 12)).getContent();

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
    void auditServicePaginatedQueriesNormalizePageableAndMapResults() {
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

        Pageable oversizedAndSorted = PageRequest.of(0, 500, Sort.by(Sort.Direction.ASC, "id"));

        when(auditEventRepository.findAllByOrderByCreatedAtDescIdDesc(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(e2, e1), inv.getArgument(0), 2));
        when(auditEventRepository.findByEventTypeOrderByCreatedAtDescIdDesc(
                eq(AuditEventType.LOW_STOCK_ALERT), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(e2), inv.getArgument(1), 1));
        when(auditEventRepository.findByOrderNumberOrderByCreatedAtDescIdDesc(eq("ORD-100"), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(e2, e1), inv.getArgument(1), 2));
        when(auditEventRepository.findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc(
                eq("ORD-100"), eq(AuditEventType.LOW_STOCK_ALERT), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(e1), inv.getArgument(2), 1));

        Page<AuditEventDto> allPage = auditService.getEventsByType(null, oversizedAndSorted);
        assertThat(allPage.getContent()).hasSize(2);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(auditEventRepository).findAllByOrderByCreatedAtDescIdDesc(pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();

        Page<AuditEventDto> lowStockPage = auditService.getEventsByType(
                AuditEventType.LOW_STOCK_ALERT, PageRequest.of(0, 12));
        assertThat(lowStockPage.getContent())
                .extracting(AuditEventDto::getEventType)
                .containsExactly(AuditEventType.LOW_STOCK_ALERT);

        assertThat(auditService.getEventsForOrder("ORD-100", PageRequest.of(0, 12)).getContent()).hasSize(2);
        assertThat(auditService.getCustomerEventsForOrder("ORD-100", PageRequest.of(0, 12)).getContent())
                .extracting(AuditEventDto::getEventType)
                .containsExactly(AuditEventType.ORDER_CREATED);
    }

    @Test
    void orderServicePaginatedGetAllOrdersPreservesIdOrderEnforcesRoleAndShortCircuitsEmpty() {
        CustomerOrder older = CustomerOrder.builder()
                .id(10L)
                .orderNumber("ORD-010")
                .customerName("Alice")
                .customerEmail("alice@example.com")
                .shippingAddress("Str. 1")
                .status(OrderStatus.NEW)
                .subtotal(Money.ofRon(new BigDecimal("100.00")))
                .totalDiscount(Money.zeroRon())
                .finalTotal(Money.ofRon(new BigDecimal("100.00")))
                .build();
        CustomerOrder newer = CustomerOrder.builder()
                .id(20L)
                .orderNumber("ORD-020")
                .customerName("Bob")
                .customerEmail("bob@example.com")
                .shippingAddress("Str. 2")
                .status(OrderStatus.PAID)
                .subtotal(Money.ofRon(new BigDecimal("200.00")))
                .totalDiscount(Money.zeroRon())
                .finalTotal(Money.ofRon(new BigDecimal("200.00")))
                .build();

        Pageable oversizedAndSorted = PageRequest.of(0, 500, Sort.by(Sort.Direction.ASC, "orderNumber"));
        when(customerOrderRepository.findOrderIdsPage(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(20L, 10L), inv.getArgument(0), 2));
        // Intentionally return in reverse order to verify IN-clause re-ordering
        when(customerOrderRepository.findWithItemsByIdIn(List.of(20L, 10L)))
                .thenReturn(List.of(older, newer));

        Page<OrderDto> adminPage = orderService.getAllOrders(1L, UserRole.ADMIN, oversizedAndSorted);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(customerOrderRepository).findOrderIdsPage(pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();
        assertThat(adminPage.getContent()).extracting(OrderDto::getOrderNumber)
                .containsExactly("ORD-020", "ORD-010");

        // Customer must ignore filterUserId and query own userId
        when(customerOrderRepository.findOrderIdsPageByUserId(eq(55L), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(1), 0));

        Page<OrderDto> emptyCustomerPage = orderService.getAllOrders(55L, UserRole.CUSTOMER, 999L, PageRequest.of(0, 12));
        assertThat(emptyCustomerPage.getContent()).isEmpty();
        assertThat(emptyCustomerPage.getTotalElements()).isZero();
        verify(customerOrderRepository).findOrderIdsPageByUserId(eq(55L), any(Pageable.class));
        verify(customerOrderRepository, never()).findWithItemsByIdIn(List.of());
    }
}
