package com.csie.proiectmpai.service.observer;

import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.entity.AuditEvent;
import com.csie.proiectmpai.repository.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class AuditLogOrderObserver implements OrderObserver {
    private final AuditEventRepository auditEventRepository;

    @Override
    public void onOrderEvent(OrderEvent event) {
        final AuditEvent auditEvent = AuditEvent.builder()
                .eventType(event.getEventType())
                .orderNumber(event.getOrderNumber())
                .message(event.getMessage())
                .build();

        auditEventRepository.save(auditEvent);

        log.info("Audit event saved: type={}, order={}, message={}",
                event.getEventType(),
                event.getOrderNumber(),
                event.getMessage());
    }
}