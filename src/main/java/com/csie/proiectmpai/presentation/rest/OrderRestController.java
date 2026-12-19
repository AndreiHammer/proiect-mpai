package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.PageResponseDto;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.service.AuditService;
import com.csie.proiectmpai.service.CustomUserDetails;
import com.csie.proiectmpai.service.OrderService;
import com.csie.proiectmpai.utils.PaginationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class OrderRestController {
    private final OrderService orderService;
    private final AuditService auditService;

    @GetMapping("/orders")
    public ResponseEntity<PageResponseDto<OrderDto>> getAllOrders(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) Long userId,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable
    ) {
        return ResponseEntity.ok(PageResponseDto.from(
                orderService.getAllOrders(currentUser.getUserId(), currentUser.getRole(), userId, pageable)));
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<OrderDto> getOrderById(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getOrderById(orderId, currentUser.getUserId(), currentUser.getRole()));
    }

    @GetMapping("/orders/{orderNumber}/by-number")
    public ResponseEntity<OrderDto> getOrderByOrderNumber(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String orderNumber) {
        return ResponseEntity.ok(orderService.getOrderByOrderNumber(orderNumber, currentUser.getUserId(), currentUser.getRole()));
    }

    @PostMapping("/orders/{orderId}/actions/{action}")
    public ResponseEntity<OrderDto> applyAction(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long orderId,
            @PathVariable OrderAction action) {
        return ResponseEntity.ok(orderService.applyAction(orderId, action, currentUser.getUserId(), currentUser.getRole()));
    }

    @GetMapping("/orders/{orderId}/audit")
    public ResponseEntity<PageResponseDto<AuditEventDto>> getOrderAuditEvents(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long orderId,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        final OrderDto order = orderService.getOrderById(orderId, currentUser.getUserId(), currentUser.getRole());
        return ResponseEntity.ok(PageResponseDto.from(
                auditService.getEventsForOrder(order.getOrderNumber(), pageable)));
    }

    @GetMapping("/orders/customer/{orderId}/audit")
    public ResponseEntity<PageResponseDto<AuditEventDto>> getCustomerOrderAuditEvents(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long orderId,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        final OrderDto order = orderService.getOrderById(orderId, currentUser.getUserId(), currentUser.getRole());
        return ResponseEntity.ok(PageResponseDto.from(
                auditService.getCustomerEventsForOrder(order.getOrderNumber(), pageable)));
    }

    @GetMapping("/orders/audit")
    public ResponseEntity<PageResponseDto<AuditEventDto>> getAuditEvents(
            @RequestParam(required = false) AuditEventType eventType,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(auditService.getEventsByType(eventType, pageable)));
    }
}
