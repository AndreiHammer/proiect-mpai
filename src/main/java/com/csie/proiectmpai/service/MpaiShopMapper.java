package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.entity.*;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static com.csie.proiectmpai.utils.ShopUtils.scaleMoney;
import static com.csie.proiectmpai.utils.ShopUtils.trimOrNull;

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
            return scaleMoney(BigDecimal.ZERO);
        }
        return scaleMoney(cartItem.getProduct().getPrice()
                .multiply(BigDecimal.valueOf(cartItem.getQuantity())));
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

    public Product toProduct(ProductForm productForm) {
        return Product.builder()
                .sku(trimOrNull(productForm.getSku()))
                .name(trimOrNull(productForm.getName()))
                .description(trimOrNull(productForm.getDescription()))
                .category(productForm.getCategory())
                .price(scaleMoney(productForm.getPrice()))
                .stockQuantity(productForm.getStockQuantity())
                .build();
    }

    public ProductForm toProductForm(ProductDto productDto) {
        return ProductForm.builder()
                .id(productDto.getId())
                .sku(productDto.getSku())
                .name(productDto.getName())
                .description(productDto.getDescription())
                .category(productDto.getProductCategory())
                .price(scaleMoney(productDto.getPrice()))
                .stockQuantity(productDto.getStockQuantity())
                .build();
    }

    public Promotion toPromotion(PromotionForm promotionForm) {
        final BigDecimal discountValue = promotionForm.getType() == PromotionType.BUY_TWO_GET_ONE
                ? null
                : scaleMoney(promotionForm.getDiscountValue());

        return Promotion.builder()
                .name(trimOrNull(promotionForm.getName()))
                .description(trimOrNull(promotionForm.getDescription()))
                .type(promotionForm.getType())
                .targetCategory(promotionForm.getTargetCategory())
                .discountValue(discountValue)
                .minOrderAmount(scaleMoney(promotionForm.getMinOrderAmount()))
                .priority(promotionForm.getPriority())
                .bundlePromotion(promotionForm.isBundlePromotion())
                .active(promotionForm.isActive())
                .build();
    }

    public PromotionForm toPromotionForm(PromotionDto promotion) {
        return PromotionForm.builder()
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

}
