package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.repository.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuditService {
    private final AuditEventRepository auditEventRepository;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public List<AuditEventDto> getAllEvents() {
        log.debug("Fetching all audit events");
        final List<AuditEventDto> events = auditEventRepository.findAllByOrderByCreatedAtDescIdDesc().stream()
                .map(mpaiShopMapper::toAuditEventDto)
                .toList();
        log.debug("Fetched {} audit events", events.size());
        return events;
    }

    @Transactional(readOnly = true)
    public List<AuditEventDto> getEventsForOrder(String orderNumber) {
        log.debug("Fetching audit events for order {}", orderNumber);
        final List<AuditEventDto> events = auditEventRepository
                .findByOrderNumberOrderByCreatedAtDescIdDesc(orderNumber).stream()
                .map(mpaiShopMapper::toAuditEventDto)
                .toList();
        if (events.isEmpty()) {
            log.info("No audit events found for order {}", orderNumber);
        } else {
            log.debug("Fetched {} audit events for order {}", events.size(), orderNumber);
        }
        return events;
    }

    @Transactional(readOnly = true)
    public List<AuditEventDto> getEventsByType(AuditEventType eventType) {
        if (eventType == null) {
            return getAllEvents();
        }
        log.debug("Fetching audit events of type {}", eventType);
        final List<AuditEventDto> events = auditEventRepository
                .findByEventTypeOrderByCreatedAtDescIdDesc(eventType).stream()
                .map(mpaiShopMapper::toAuditEventDto)
                .toList();
        log.debug("Fetched {} audit events of type {}", events.size(), eventType);
        return events;
    }

    @Transactional(readOnly = true)
    public List<AuditEventDto> getCustomerEventsForOrder(String orderNumber) {
        return auditEventRepository
                .findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc(
                        orderNumber, AuditEventType.LOW_STOCK_ALERT)
                .stream()
                .map(mpaiShopMapper::toAuditEventDto)
                .toList();
    }
}