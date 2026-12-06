package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.entity.Promotion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;

public class BuyTwoGetOneDecorator extends PromotionDecorator {
    public BuyTwoGetOneDecorator(CartPricing delegate, Promotion promotion) {
        super(delegate, promotion);
    }

    @Override
    protected BigDecimal computeDiscount(PricingContext context, PricingBreakdown current) {
        final List<PricingLineItem> items = context.getItems() == null
                ? Collections.emptyList()
                : context.getItems();

        BigDecimal discount = BigDecimal.ZERO;

        for (PricingLineItem item : items) {
            if (item == null
                    || !matchesTargetCategory(item)
                    || item.getQuantity() == null
                    || item.getQuantity() < 3
                    || item.getUnitPrice() == null) {
                continue;
            }

            final int freeUnits = item.getQuantity() / 3;
            discount = discount.add(item.getUnitPrice().multiply(BigDecimal.valueOf(freeUnits)));
        }

        return discount.setScale(2, RoundingMode.HALF_UP);
    }
}
