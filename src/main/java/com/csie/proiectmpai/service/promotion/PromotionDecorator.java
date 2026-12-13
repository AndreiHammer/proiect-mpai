package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.AppliedDiscountDto;
import com.csie.proiectmpai.model.dto.MoneyDto;
import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.valueobject.Money;
import lombok.RequiredArgsConstructor;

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

        final Money rawDiscount = computeDiscount(context, current);
        if (rawDiscount == null || rawDiscount.isZeroOrNegative()) {
            return current;
        }

        return applyDiscount(current, rawDiscount);
    }

    protected abstract Money computeDiscount(PricingContext context, PricingBreakdown current);

    protected boolean matchesTargetCategory(PricingLineItem item) {
        return promotion.getTargetCategory() == null
                || promotion.getTargetCategory().equals(item.getCategory());
    }

    private boolean isEligible(PricingBreakdown current) {
        if (current.getFinalTotal() == null || current.getFinalTotal().isZeroOrNegative()) {
            return false;
        }
        if (promotion.getMinOrderAmount() == null) {
            return true;
        }
        return current.getFinalTotal().getCurrencyCode() == promotion.getMinOrderAmount().getCurrencyCode()
                && current.getFinalTotal().isGreaterThanOrEqualTo(promotion.getMinOrderAmount());
    }

    private PricingBreakdown applyDiscount(PricingBreakdown current, Money rawDiscount) {
        final Money actualDiscount = rawDiscount.min(current.getFinalTotal());

        final List<AppliedDiscountDto> currentAppliedDiscounts = new ArrayList<>(current.getAppliedDiscounts());
        currentAppliedDiscounts.add(buildAppliedDiscount(actualDiscount));

        return PricingBreakdown.builder()
                .subtotal(current.getSubtotal())
                .appliedDiscounts(currentAppliedDiscounts)
                .totalDiscount(current.getTotalDiscount().add(actualDiscount))
                .finalTotal(current.getFinalTotal().subtract(actualDiscount))
                .build();
    }

    private AppliedDiscountDto buildAppliedDiscount(Money actualDiscount) {
        return AppliedDiscountDto.builder()
                .promotionId(promotion.getId())
                .promotionName(promotion.getName())
                .promotionType(promotion.getType())
                .discountAmount(MoneyDto.builder()
                        .amount(actualDiscount.getAmount())
                        .currency(actualDiscount.getCurrencyCode())
                        .build())
                .description(promotion.getDescription())
                .build();
    }
}
