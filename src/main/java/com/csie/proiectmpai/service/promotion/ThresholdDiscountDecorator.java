package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.entity.Promotion;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class ThresholdDiscountDecorator extends PromotionDecorator {
    public ThresholdDiscountDecorator(CartPricing delegate, Promotion promotion) {
        super(delegate, promotion);
    }

    @Override
    protected BigDecimal computeDiscount(PricingContext context, PricingBreakdown current) {
        if (promotion.getDiscountValue() == null || promotion.getDiscountValue().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        return promotion.getDiscountValue().setScale(2, RoundingMode.HALF_UP);
    }
}
