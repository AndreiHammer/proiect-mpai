package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.service.AuditService;
import com.csie.proiectmpai.service.CustomUserDetails;
import com.csie.proiectmpai.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class OrderRestController {
    private final OrderService orderService;
    private final AuditService auditService;

    @GetMapping("/orders")
    public ResponseEntity<List<OrderDto>> getAllOrders(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestParam(required = false) Long userId
    ) {
        return ResponseEntity.ok(orderService.getAllOrders(currentUser.getUserId(), currentUser.getRole(), userId));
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
    public ResponseEntity<List<AuditEventDto>> getOrderAuditEvents(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long orderId) {
        final OrderDto order = orderService.getOrderById(orderId, currentUser.getUserId(), currentUser.getRole());
        return ResponseEntity.ok(auditService.getEventsForOrder(order.getOrderNumber()));
    }

    @GetMapping("/orders/customer/{orderId}/audit")
    public ResponseEntity<List<AuditEventDto>> getCustomerOrderAuditEvents(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable Long orderId) {
        final OrderDto order = orderService.getOrderById(orderId, currentUser.getUserId(), currentUser.getRole());
        return ResponseEntity.ok(auditService.getCustomerEventsForOrder(order.getOrderNumber()));
    }

    @GetMapping("/orders/audit")
    public ResponseEntity<List<AuditEventDto>> getAuditEvents(@RequestParam(required = false) AuditEventType eventType) {
        return ResponseEntity.ok(auditService.getEventsByType(eventType));
    }
}
