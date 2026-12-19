package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.OrderItem;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.service.observer.OrderEventPublisher;
import com.csie.proiectmpai.service.state.OrderStateResolver;
import com.csie.proiectmpai.utils.PaginationUtils;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class OrderService {
    private final CustomerOrderRepository customerOrderRepository;
    private final OrderStateResolver orderStateResolver;
    private final OrderEventPublisher orderEventPublisher;
    private final MpaiShopMapper mpaiShopMapper;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public Page<OrderDto> getAllOrders(Long userId, UserRole role, Pageable pageable) {
        return getAllOrders(userId, role, null, pageable);
    }

    @Transactional(readOnly = true)
    public Page<OrderDto> getAllOrders(Long userId, UserRole role, Long filterUserId, Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<Long> idPage = fetchOrderIdsPage(userId, role, filterUserId, normalized);

        if (idPage.isEmpty()) {
            return new PageImpl<>(List.of(), idPage.getPageable(), idPage.getTotalElements());
        }

        final Map<Long, CustomerOrder> ordersById = customerOrderRepository
                .findWithItemsByIdIn(idPage.getContent()).stream()
                .collect(Collectors.toMap(CustomerOrder::getId, Function.identity()));

        final List<OrderDto> orders = idPage.getContent().stream()
                .map(ordersById::get)
                .filter(Objects::nonNull)
                .map(order -> toOrderDto(order, role))
                .toList();

        log.debug("Fetched page {} ({} of {} orders) for userId={} (role={}, filterUserId={})",
                idPage.getNumber(), orders.size(), idPage.getTotalElements(), userId, role, filterUserId);
        return new PageImpl<>(orders, idPage.getPageable(), idPage.getTotalElements());
    }

    private Page<Long> fetchOrderIdsPage(Long userId, UserRole role, Long filterUserId, Pageable normalized) {
        if (role == UserRole.ADMIN) {
            return filterUserId != null
                    ? customerOrderRepository.findOrderIdsPageByUserId(filterUserId, normalized)
                    : customerOrderRepository.findOrderIdsPage(normalized);
        }
        return customerOrderRepository.findOrderIdsPageByUserId(userId, normalized);
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderById(Long orderId, Long userId, UserRole role) {
        log.debug("Fetching order by id {} for userId={} (role={})", orderId, userId, role);
        final CustomerOrder order = findOrderForUser(orderId, userId, role);
        return toOrderDto(order, role);
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderByOrderNumber(String orderNumber, Long userId, UserRole role) {
        log.debug("Fetching order by order number {} for userId={} (role={})", orderNumber, userId, role);
        final boolean isAdmin = role == UserRole.ADMIN;
        return (isAdmin
                ? customerOrderRepository.findByOrderNumber(orderNumber)
                : customerOrderRepository.findByOrderNumberAndUserId(orderNumber, userId))
                .map(order -> toOrderDto(order, role))
                .orElseThrow(() -> new EntityNotFoundException("Order not found with order number: " + orderNumber));
    }

    @Transactional
    public OrderDto applyAction(Long orderId, OrderAction action, Long userId, UserRole role) {
        if (action == null || !action.isAllowedFor(role)) {
            log.warn("Rejected unauthorized action {} by userId={} (role={}) on orderId={}",
                    action, userId, role, orderId);
            throw new AccessDeniedException("Role " + role + " is not permitted to perform action: " + action);
        }

        final CustomerOrder order = findOrderForUser(orderId, userId, role);
        final OrderStatus previousStatus = order.getStatus();
        final OrderStatus newStatus = orderStateResolver.transition(previousStatus, action);

        order.setStatus(newStatus);
        customerOrderRepository.saveAndFlush(order);

        if (action == OrderAction.CANCEL) {
            restoreStockOnCancelledOrder(order);
        }

        publishStatusChange(order, action, previousStatus, newStatus);

        log.info("Order {}:{} transitioned from {} to {} by userId={} (role={})",
                order.getId(), order.getOrderNumber(), previousStatus, newStatus, userId, role);

        return toOrderDto(order, role);
    }

    private CustomerOrder findOrderForUser(Long orderId, Long userId, UserRole role) {
        final boolean isAdmin = role == UserRole.ADMIN;
        return (isAdmin
                ? customerOrderRepository.findWithItemsById(orderId)
                : customerOrderRepository.findWithItemsByIdAndUserId(orderId, userId))
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));
    }

    private OrderDto toOrderDto(CustomerOrder order, UserRole role) {
        return mpaiShopMapper.toOrderDto(order, getAllowedActionsForRole(order.getStatus(), role));
    }

    private List<OrderAction> getAllowedActionsForRole(OrderStatus status, UserRole role) {
        return orderStateResolver.getAllowedActions(status).stream()
                .filter(action -> action.isAllowedFor(role))
                .toList();
    }

    private void restoreStockOnCancelledOrder(CustomerOrder order) {
        final Map<Long, Integer> quantitiesByProductId = new TreeMap<>();
        for (OrderItem item : order.getItems()) {
            if (item.getProductId() == null || item.getQuantity() == null || item.getQuantity() <= 0) {
                continue;
            }
            quantitiesByProductId.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }

        for (Map.Entry<Long, Integer> entry : quantitiesByProductId.entrySet()) {
            final int updated = productRepository.incrementStock(entry.getKey(), entry.getValue());
            if (updated == 0) {
                log.warn("Skipping stock restore for cancelled order {}: productId={} no longer exists",
                        order.getOrderNumber(), entry.getKey());
            }
        }
    }

    private void publishStatusChange(CustomerOrder order, OrderAction action,
                                     OrderStatus previousStatus, OrderStatus newStatus) {
        orderEventPublisher.publish(OrderEvent.builder()
                .eventType(action == OrderAction.CANCEL
                        ? AuditEventType.ORDER_CANCELLED
                        : AuditEventType.ORDER_STATUS_CHANGED)
                .orderNumber(order.getOrderNumber())
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .message(String.format("Order %s transitioned from %s to %s (%s)",
                        order.getOrderNumber(), previousStatus, newStatus, action))
                .build());
    }
}
