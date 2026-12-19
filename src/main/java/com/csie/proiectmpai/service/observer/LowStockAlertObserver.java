package com.csie.proiectmpai.service.observer;

import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.repository.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@Slf4j
@RequiredArgsConstructor
public class LowStockAlertObserver implements OrderObserver {
    public static final int LOW_STOCK_THRESHOLD = 3;

    private final AuditEventRepository auditEventRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onOrderEvent(OrderEvent event) {
        if (event.getEventType() != AuditEventType.ORDER_CREATED
                || event.getAffectedProducts() == null) {
            return;
        }

        for (ProductDto product : event.getAffectedProducts()) {
            if (product.getStockQuantity() != null
                    && product.getStockQuantity() <= LOW_STOCK_THRESHOLD) {
                final String message = "Low stock alert for " + product.getName()
                        + " (" + product.getSku() + "): "
                        + product.getStockQuantity() + " remaining";

                final AuditEvent auditEvent = AuditEvent.builder()
                        .eventType(AuditEventType.LOW_STOCK_ALERT)
                        .orderNumber(event.getOrderNumber())
                        .message(message)
                        .build();

                auditEventRepository.save(auditEvent);

                log.warn("Low stock alert for order {}: {} ({}) has {} remaining",
                        event.getOrderNumber(),
                        product.getName(),
                        product.getSku(),
                        product.getStockQuantity());
            }
        }
    }
}