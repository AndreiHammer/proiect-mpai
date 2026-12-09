package com.csie.proiectmpai.service.observer;

import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.repository.AuditEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class OrderObserverTest {

    @Mock
    private AuditEventRepository auditEventRepository;

    @Test
    void auditLogObserverPersistsMatchingAuditEvent() {
        AuditLogOrderObserver observer = new AuditLogOrderObserver(auditEventRepository);
        OrderEvent event = OrderEvent.builder()
                .eventType(AuditEventType.ORDER_CREATED)
                .orderNumber("ORD-TEST-001")
                .newStatus(OrderStatus.NEW)
                .message("Order placed")
                .build();

        observer.onOrderEvent(event);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditEventRepository).save(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo(AuditEventType.ORDER_CREATED);
        assertThat(captor.getValue().getOrderNumber()).isEqualTo("ORD-TEST-001");
        assertThat(captor.getValue().getMessage()).isEqualTo("Order placed");
    }

    @Test
    void lowStockAlertObserverSavesAlertsOnlyWhenOrderCreatedAndStockAtOrBelowThreshold() {
        LowStockAlertObserver observer = new LowStockAlertObserver(auditEventRepository);

        ProductDto lowStock = ProductDto.builder()
                .sku("ELEC-003")
                .name("SSD NVMe 1TB")
                .stockQuantity(3)
                .build();
        ProductDto healthyStock = ProductDto.builder()
                .sku("BOOK-001")
                .name("Clean Code")
                .stockQuantity(10)
                .build();

        OrderEvent createdEvent = OrderEvent.builder()
                .eventType(AuditEventType.ORDER_CREATED)
                .orderNumber("ORD-TEST-002")
                .newStatus(OrderStatus.NEW)
                .message("Created")
                .affectedProducts(List.of(lowStock, healthyStock))
                .build();

        observer.onOrderEvent(createdEvent);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditEventRepository).save(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo(AuditEventType.LOW_STOCK_ALERT);
        assertThat(captor.getValue().getOrderNumber()).isEqualTo("ORD-TEST-002");
        assertThat(captor.getValue().getMessage()).contains("ELEC-003").contains("3 remaining");
    }

    @Test
    void lowStockAlertObserverIgnoresNonOrderCreatedEvents() {
        LowStockAlertObserver observer = new LowStockAlertObserver(auditEventRepository);
        OrderEvent statusChanged = OrderEvent.builder()
                .eventType(AuditEventType.ORDER_STATUS_CHANGED)
                .orderNumber("ORD-TEST-003")
                .previousStatus(OrderStatus.NEW)
                .newStatus(OrderStatus.PAID)
                .affectedProducts(List.of(ProductDto.builder().sku("ACC-002").name("Mouse").stockQuantity(1).build()))
                .build();

        observer.onOrderEvent(statusChanged);

        verifyNoInteractions(auditEventRepository);
    }

    @Test
    void publisherNotifiesAllRegisteredObserversAndIsolatesFailures() {
        OrderObserver failingObserver = mock(OrderObserver.class);
        OrderObserver healthyObserver = mock(OrderObserver.class);
        doThrow(new RuntimeException("Observer boom")).when(failingObserver).onOrderEvent(any());

        OrderEventPublisher publisher = new OrderEventPublisher(List.of(failingObserver));
        publisher.register(healthyObserver);

        OrderEvent event = OrderEvent.builder()
                .eventType(AuditEventType.ORDER_CREATED)
                .orderNumber("ORD-TEST-004")
                .newStatus(OrderStatus.NEW)
                .message("Created")
                .build();

        publisher.publish(event);
        verify(failingObserver).onOrderEvent(event);
        verify(healthyObserver).onOrderEvent(event);

        publisher.unregister(healthyObserver);
        publisher.publish(null);
        verify(healthyObserver, never()).onOrderEvent(null);
    }
}
