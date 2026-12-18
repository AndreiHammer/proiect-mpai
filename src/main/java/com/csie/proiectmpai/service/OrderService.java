package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.OrderItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.service.observer.OrderEventPublisher;
import com.csie.proiectmpai.service.state.OrderStateResolver;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    public List<OrderDto> getAllOrders(Long userId, UserRole role) {
        return getAllOrders(userId, role, null);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getAllOrders(Long userId, UserRole role, Long filterUserId) {
        final boolean isAdmin = role == UserRole.ADMIN;
        final List<CustomerOrder> entities;
        if (isAdmin) {
            entities = filterUserId != null
                    ? customerOrderRepository.findAllByUserIdOrderByCreatedAtDesc(filterUserId)
                    : customerOrderRepository.findAllByOrderByCreatedAtDesc();
        } else {
            entities = customerOrderRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        }

        final List<OrderDto> orders = entities.stream()
                .map(order -> toOrderDto(order, role))
                .toList();

        log.debug("Fetched {} orders for userId={} (role={}, filterUserId={})",
                orders.size(), userId, role, filterUserId);
        return orders;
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
        customerOrderRepository.save(order);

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
        final Set<Long> productIds = order.getItems().stream()
                .filter(item -> item.getProductId() != null && item.getQuantity() != null)
                .map(OrderItem::getProductId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (productIds.isEmpty()) {
            return;
        }

        final Map<Long, Product> productsById = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        final Set<Product> productsToSave = new LinkedHashSet<>();
        for (OrderItem item : order.getItems()) {
            if (item.getProductId() == null || item.getQuantity() == null) {
                continue;
            }
            final Product product = productsById.get(item.getProductId());
            if (product == null) {
                log.warn("Skipping stock restore for cancelled order {}: productId={} no longer exists",
                        order.getOrderNumber(), item.getProductId());
                continue;
            }
            final int currentStock = product.getStockQuantity() == null ? 0 : product.getStockQuantity();
            product.setStockQuantity(currentStock + item.getQuantity());
            productsToSave.add(product);
        }

        if (!productsToSave.isEmpty()) {
            productRepository.saveAll(productsToSave);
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
