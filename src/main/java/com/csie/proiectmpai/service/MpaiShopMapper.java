package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.entity.*;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

@Component
public class MpaiShopMapper {

    public ProductDto toProductDto(Product product) {

        return ProductDto.builder()
                .id(product.getId())
                .sku(product.getSku())
                .name(product.getName())
                .description(product.getDescription())
                .productCategory(product.getCategory())
                .price(product.getPrice())
                .stockQuantity(product.getStockQuantity())
                .build();
    }

    public CartItemDto toCartItemDto(CartItem cartItem) {
        return CartItemDto.builder()
                .id(cartItem.getId())
                .productId(cartItem.getProduct().getId())
                .productName(cartItem.getProduct().getName())
                .productSku(cartItem.getProduct().getSku())
                .productCategory(cartItem.getProduct().getCategory())
                .unitPrice(cartItem.getProduct().getPrice())
                .quantity(cartItem.getQuantity())
                .availableStock(cartItem.getProduct().getStockQuantity())
                .lineTotal(getLineTotal(cartItem))
                .build();
    }

    public PricingLineItem toPricingLineItem(CartItem cartItem) {
        return PricingLineItem.builder()
                .productId(cartItem.getProduct().getId())
                .productName(cartItem.getProduct().getName())
                .category(cartItem.getProduct().getCategory())
                .unitPrice(cartItem.getProduct().getPrice())
                .quantity(cartItem.getQuantity())
                .lineTotal(getLineTotal(cartItem))
                .build();
    }

    private BigDecimal getLineTotal(CartItem cartItem) {
        if (cartItem.getProduct() == null
                || cartItem.getProduct().getPrice() == null
                || cartItem.getQuantity() == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return cartItem.getProduct().getPrice()
                .multiply(BigDecimal.valueOf(cartItem.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public PromotionDto toPromotionDto(Promotion promotion) {
        return PromotionDto.builder()
                .id(promotion.getId())
                .name(promotion.getName())
                .description(promotion.getDescription())
                .type(promotion.getType())
                .targetCategory(promotion.getTargetCategory())
                .discountValue(promotion.getDiscountValue())
                .minOrderAmount(promotion.getMinOrderAmount())
                .priority(promotion.getPriority())
                .bundlePromotion(promotion.isBundlePromotion())
                .active(promotion.isActive())
                .build();
    }

    public OrderItemDto toOrderItemDto(OrderItem orderItem) {
        return OrderItemDto.builder()
                .id(orderItem.getId())
                .productId(orderItem.getProductId())
                .productName(orderItem.getProductName())
                .unitPrice(orderItem.getUnitPrice())
                .quantity(orderItem.getQuantity())
                .lineTotal(orderItem.getLineTotal())
                .build();
    }

    public OrderDto toOrderDto(CustomerOrder order, List<OrderAction> allowedActions) {

        return OrderDto.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .customerName(order.getCustomerName())
                .customerEmail(order.getCustomerEmail())
                .shippingAddress(order.getShippingAddress())
                .orderStatus(order.getStatus())
                .subtotal(order.getSubtotal())
                .totalDiscount(order.getTotalDiscount())
                .finalTotal(order.getFinalTotal())
                .appliedPromotionsSummary(order.getAppliedPromotionsSummary())
                .createdAt(order.getCreatedAt())
                .items(Optional.ofNullable(order.getItems())
                        .map(items -> items.stream()
                                .map(this::toOrderItemDto)
                                .toList())
                        .orElse(List.of()))
                .allowedActions(Optional.ofNullable(allowedActions)
                        .map(List::copyOf)
                        .orElse(List.of()))
                .build();
    }

    public AuditEventDto toAuditEventDto(AuditEvent auditEvent) {
        return AuditEventDto.builder()
                .id(auditEvent.getId())
                .eventType(auditEvent.getEventType())
                .orderNumber(auditEvent.getOrderNumber())
                .message(auditEvent.getMessage())
                .createdAt(auditEvent.getCreatedAt())
                .build();
    }

    public OrderItem toOrderItem(CartItem cartItem) {
        return OrderItem.builder()
                .productId(cartItem.getProduct().getId())
                .productName(cartItem.getProduct().getName())
                .unitPrice(cartItem.getProduct().getPrice())
                .quantity(cartItem.getQuantity())
                .lineTotal(getLineTotal(cartItem))
                .build();
    }

}
