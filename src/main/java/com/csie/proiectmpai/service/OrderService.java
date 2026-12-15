package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.OrderDto;
import com.csie.proiectmpai.model.dto.OrderEvent;
import com.csie.proiectmpai.model.entity.CustomerOrder;
import com.csie.proiectmpai.model.entity.OrderItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import com.csie.proiectmpai.repository.CustomerOrderRepository;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.service.observer.OrderEventPublisher;
import com.csie.proiectmpai.service.state.OrderStateResolver;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    public List<OrderDto> getAllOrders() {
        final List<OrderDto> orders = customerOrderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toOrderDto)
                .toList();

        log.debug("Fetched {} orders", orders.size());
        return orders;
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderById(Long orderId) {
        log.debug("Fetching order by id {}", orderId);
        return customerOrderRepository.findWithItemsById(orderId)
                .map(this::toOrderDto)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));
    }

    @Transactional(readOnly = true)
    public OrderDto getOrderByOrderNumber(String orderNumber) {
        log.debug("Fetching order by order number {}", orderNumber);
        return customerOrderRepository.findByOrderNumber(orderNumber)
                .map(this::toOrderDto)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with order number: " + orderNumber));
    }

    @Transactional
    public OrderDto applyAction(Long orderId, OrderAction action) {
        final CustomerOrder order = customerOrderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));

        final OrderStatus previousStatus = order.getStatus();

        final OrderStatus newStatus = orderStateResolver.transition(previousStatus, action);

        order.setStatus(newStatus);
        customerOrderRepository.save(order);

        if (action == OrderAction.CANCEL) {
            restoreStockOnCancelledOrder(order);
        }

        publishStatusChange(order, action, previousStatus, newStatus);

        log.info("Order {}:{} transitioned from {} to {}",
                order.getId(), order.getOrderNumber(), previousStatus, newStatus);

        return toOrderDto(order);
    }

    private OrderDto toOrderDto(CustomerOrder order) {
        return mpaiShopMapper.toOrderDto(order, orderStateResolver.getAllowedActions(order.getStatus()));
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
