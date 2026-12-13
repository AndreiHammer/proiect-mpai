package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.*;
import com.csie.proiectmpai.model.form.*;
import com.csie.proiectmpai.model.entity.*;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.valueobject.Money;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static com.csie.proiectmpai.utils.ShopUtils.extractAmount;
import static com.csie.proiectmpai.utils.ShopUtils.scaleMoney;
import static com.csie.proiectmpai.utils.ShopUtils.toRonOrNull;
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
                .price(toMoneyDto(product.getPrice()))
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
                .unitPrice(toMoneyDto(cartItem.getProduct().getPrice()))
                .quantity(cartItem.getQuantity())
                .availableStock(cartItem.getProduct().getStockQuantity())
                .lineTotal(toMoneyDto(getLineTotal(cartItem)))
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

    private Money getLineTotal(CartItem cartItem) {
        if (cartItem.getProduct() == null
                || cartItem.getProduct().getPrice() == null
                || cartItem.getQuantity() == null) {
            return Money.zeroRon();
        }
        return cartItem.getProduct().getPrice().multiply(cartItem.getQuantity());
    }

    public PromotionDto toPromotionDto(Promotion promotion) {
        return PromotionDto.builder()
                .id(promotion.getId())
                .name(promotion.getName())
                .description(promotion.getDescription())
                .type(promotion.getType())
                .targetCategory(promotion.getTargetCategory())
                .discountPercentage(promotion.getDiscountPercentage())
                .discountAmount(toMoneyDto(promotion.getDiscountAmount()))
                .minOrderAmount(toMoneyDto(promotion.getMinOrderAmount()))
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
                .unitPrice(toMoneyDto(orderItem.getUnitPrice()))
                .quantity(orderItem.getQuantity())
                .lineTotal(toMoneyDto(orderItem.getLineTotal()))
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
                .subtotal(toMoneyDto(order.getSubtotal()))
                .totalDiscount(toMoneyDto(order.getTotalDiscount()))
                .finalTotal(toMoneyDto(order.getFinalTotal()))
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
                .price(toRonOrNull(productForm.getPrice()))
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
                .price(extractAmount(productDto.getPrice()))
                .stockQuantity(productDto.getStockQuantity())
                .build();
    }

    public Promotion toPromotion(PromotionForm promotionForm) {
        return Promotion.builder()
                .name(trimOrNull(promotionForm.getName()))
                .description(trimOrNull(promotionForm.getDescription()))
                .type(promotionForm.getType())
                .targetCategory(promotionForm.getTargetCategory())
                .discountPercentage(promotionForm.getType() == PromotionType.PERCENTAGE
                        ? scaleMoney(promotionForm.getDiscountPercentage())
                        : null)
                .discountAmount(promotionForm.getType() == PromotionType.THRESHOLD
                        ? toRonOrNull(promotionForm.getDiscountAmount())
                        : null)
                .minOrderAmount(toRonOrNull(promotionForm.getMinOrderAmount()))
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
                .discountPercentage(promotion.getDiscountPercentage())
                .discountAmount(extractAmount(promotion.getDiscountAmount()))
                .minOrderAmount(extractAmount(promotion.getMinOrderAmount()))
                .priority(promotion.getPriority())
                .bundlePromotion(promotion.isBundlePromotion())
                .active(promotion.isActive())
                .build();
    }

    public MoneyDto toMoneyDto(Money money) {
        if (money == null) {
            return null;
        }
        return MoneyDto.builder()
                .amount(money.getAmount())
                .currency(money.getCurrencyCode())
                .build();
    }

    public Money toMoney(MoneyDto moneyDto) {
        if (moneyDto == null || moneyDto.getAmount() == null) {
            return null;
        }
        return Money.of(
                moneyDto.getAmount(),
                moneyDto.getCurrency() == null ? CurrencyCode.RON : moneyDto.getCurrency());
    }

}
