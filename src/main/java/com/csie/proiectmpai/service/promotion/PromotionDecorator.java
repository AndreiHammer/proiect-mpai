package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.AppliedDiscountDto;
import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.entity.Promotion;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@RequiredArgsConstructor
public abstract class PromotionDecorator implements CartPricing {
    protected final CartPricing delegate;
    protected final Promotion promotion;

    @Override
    public PricingBreakdown calculate(PricingContext context) {
        final PricingBreakdown current = delegate.calculate(context);

        if (current.getFinalTotal().compareTo(BigDecimal.ZERO) <= 0)
            return current;


        if (promotion.getMinOrderAmount() != null && current.getFinalTotal().compareTo(promotion.getMinOrderAmount()) < 0)
            return current;

        final BigDecimal rawDiscount = computeDiscount(context, current);

        if (rawDiscount == null || rawDiscount.compareTo(BigDecimal.ZERO) <= 0)
            return current;

        final BigDecimal actualDiscount = rawDiscount.min(current.getFinalTotal()).setScale(2, RoundingMode.HALF_UP);

        final List<AppliedDiscountDto> currentAppliedDiscounts = new ArrayList<>(current.getAppliedDiscounts());

        currentAppliedDiscounts.add(
                AppliedDiscountDto.builder()
                        .promotionId(promotion.getId())
                        .promotionName(promotion.getName())
                        .promotionType(promotion.getType())
                        .discountAmount(actualDiscount)
                        .description(promotion.getDescription())
                        .build());

        return PricingBreakdown.builder()
                .subtotal(current.getSubtotal())
                .appliedDiscounts(currentAppliedDiscounts)
                .totalDiscount(current.getTotalDiscount().add(actualDiscount).setScale(2, RoundingMode.HALF_UP))
                .finalTotal(current.getFinalTotal().subtract(actualDiscount).setScale(2, RoundingMode.HALF_UP))
                .build();
    }

    protected abstract BigDecimal computeDiscount(PricingContext context, PricingBreakdown current);

    protected boolean matchesTargetCategory(PricingLineItem item) {
        return promotion.getTargetCategory() == null
                || promotion.getTargetCategory().equals(item.getCategory());
    }
}
