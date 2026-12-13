package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.valueobject.Money;

public class ThresholdDiscountDecorator extends PromotionDecorator {
    public ThresholdDiscountDecorator(CartPricing delegate, Promotion promotion) {
        super(delegate, promotion);
    }

    @Override
    protected Money computeDiscount(PricingContext context, PricingBreakdown current) {
        final Money discountAmount = promotion.getDiscountAmount();
        if (discountAmount == null
                || discountAmount.isZeroOrNegative()
                || discountAmount.getCurrencyCode() != current.getFinalTotal().getCurrencyCode()) {
            return Money.zero(current.getFinalTotal().getCurrencyCode());
        }

        return discountAmount;
    }
}
