package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.repository.AuditEventRepository;
import com.csie.proiectmpai.utils.PaginationUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuditService {
    private final AuditEventRepository auditEventRepository;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public Page<AuditEventDto> getAllEvents(Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<AuditEventDto> events = auditEventRepository
                .findAllByOrderByCreatedAtDescIdDesc(normalized)
                .map(mpaiShopMapper::toAuditEventDto);
        log.debug("Fetched page {} ({} of {} audit events)",
                events.getNumber(), events.getNumberOfElements(), events.getTotalElements());
        return events;
    }

    @Transactional(readOnly = true)
    public Page<AuditEventDto> getEventsForOrder(String orderNumber, Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<AuditEventDto> events = auditEventRepository
                .findByOrderNumberOrderByCreatedAtDescIdDesc(orderNumber, normalized)
                .map(mpaiShopMapper::toAuditEventDto);
        log.debug("Fetched page {} ({} of {} audit events) for order {}",
                events.getNumber(), events.getNumberOfElements(), events.getTotalElements(), orderNumber);
        return events;
    }

    @Transactional(readOnly = true)
    public Page<AuditEventDto> getEventsByType(AuditEventType eventType, Pageable pageable) {
        if (eventType == null) {
            return getAllEvents(pageable);
        }
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<AuditEventDto> events = auditEventRepository
                .findByEventTypeOrderByCreatedAtDescIdDesc(eventType, normalized)
                .map(mpaiShopMapper::toAuditEventDto);
        log.debug("Fetched page {} ({} of {} audit events) of type {}",
                events.getNumber(), events.getNumberOfElements(), events.getTotalElements(), eventType);
        return events;
    }

    @Transactional(readOnly = true)
    public Page<AuditEventDto> getCustomerEventsForOrder(String orderNumber, Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        return auditEventRepository
                .findByOrderNumberAndEventTypeNotOrderByCreatedAtDescIdDesc(
                        orderNumber, AuditEventType.LOW_STOCK_ALERT, normalized)
                .map(mpaiShopMapper::toAuditEventDto);
    }
}