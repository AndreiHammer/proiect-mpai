package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.CartItemDto;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.model.entity.CartItem;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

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
}
