package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.entity.Promotion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;

public class PercentageDiscountDecorator extends PromotionDecorator {

    public PercentageDiscountDecorator(CartPricing delegate, Promotion promotion) {
        super(delegate, promotion);
    }

    @Override
    protected BigDecimal computeDiscount(PricingContext context, PricingBreakdown current) {
        if (promotion.getDiscountValue() == null || promotion.getDiscountValue().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        final BigDecimal baseAmount;
        if (promotion.getTargetCategory() == null) {
            baseAmount = current.getFinalTotal();
        } else {
            baseAmount = Optional.ofNullable(context.getItems())
                    .orElse(Collections.emptyList())
                    .stream()
                    .filter(Objects::nonNull)
                    .filter(this::matchesTargetCategory)
                    .map(PricingLineItem::getLineTotal)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        return  baseAmount.multiply(promotion.getDiscountValue()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
