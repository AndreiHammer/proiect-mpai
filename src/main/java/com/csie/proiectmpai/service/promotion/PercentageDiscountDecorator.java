package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.valueobject.Money;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;

public class PercentageDiscountDecorator extends PromotionDecorator {

    public PercentageDiscountDecorator(CartPricing delegate, Promotion promotion) {
        super(delegate, promotion);
    }

    @Override
    protected Money computeDiscount(PricingContext context, PricingBreakdown current) {
        final BigDecimal percentage = promotion.getDiscountPercentage();
        if (percentage == null || percentage.compareTo(BigDecimal.ZERO) <= 0) {
            return Money.zero(current.getFinalTotal().getCurrencyCode());
        }

        final Money baseAmount = resolveDiscountBaseAmount(context, current);
        return baseAmount.percentage(percentage);
    }

    private Money resolveDiscountBaseAmount(PricingContext context, PricingBreakdown current) {
        if (promotion.getTargetCategory() == null) {
            return current.getFinalTotal();
        }

        return Optional.ofNullable(context.getItems())
                .orElse(Collections.emptyList())
                .stream()
                .filter(Objects::nonNull)
                .filter(this::matchesTargetCategory)
                .map(PricingLineItem::getLineTotal)
                .filter(Objects::nonNull)
                .reduce(Money::add)
                .orElseGet(() -> Money.zero(current.getFinalTotal().getCurrencyCode()));
    }
}
