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

        if (!isEligible(current)) {
            return current;
        }

        final BigDecimal rawDiscount = computeDiscount(context, current);
        if (rawDiscount == null || rawDiscount.compareTo(BigDecimal.ZERO) <= 0) {
            return current;
        }

        return applyDiscount(current, rawDiscount);
    }

    protected abstract BigDecimal computeDiscount(PricingContext context, PricingBreakdown current);

    protected boolean matchesTargetCategory(PricingLineItem item) {
        return promotion.getTargetCategory() == null
                || promotion.getTargetCategory().equals(item.getCategory());
    }

    protected boolean hasNoPositiveDiscountValue() {
        return promotion.getDiscountValue() == null
                || promotion.getDiscountValue().compareTo(BigDecimal.ZERO) <= 0;
    }

    private boolean isEligible(PricingBreakdown current) {
        if (current.getFinalTotal().compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        return promotion.getMinOrderAmount() == null
                || current.getFinalTotal().compareTo(promotion.getMinOrderAmount()) >= 0;
    }

    private PricingBreakdown applyDiscount(PricingBreakdown current, BigDecimal rawDiscount) {
        final BigDecimal actualDiscount = rawDiscount.min(current.getFinalTotal())
                .setScale(2, RoundingMode.HALF_UP);

        final List<AppliedDiscountDto> currentAppliedDiscounts = new ArrayList<>(current.getAppliedDiscounts());
        currentAppliedDiscounts.add(buildAppliedDiscount(actualDiscount));

        return PricingBreakdown.builder()
                .subtotal(current.getSubtotal())
                .appliedDiscounts(currentAppliedDiscounts)
                .totalDiscount(current.getTotalDiscount().add(actualDiscount).setScale(2, RoundingMode.HALF_UP))
                .finalTotal(current.getFinalTotal().subtract(actualDiscount).setScale(2, RoundingMode.HALF_UP))
                .build();
    }

    private AppliedDiscountDto buildAppliedDiscount(BigDecimal actualDiscount) {
        return AppliedDiscountDto.builder()
                .promotionId(promotion.getId())
                .promotionName(promotion.getName())
                .promotionType(promotion.getType())
                .discountAmount(actualDiscount)
                .description(promotion.getDescription())
                .build();
    }
}
