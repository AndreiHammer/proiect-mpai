package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;

public class BaseCartPricing implements CartPricing {

    @Override
    public PricingBreakdown calculate(PricingContext context) {

        final BigDecimal subtotal = Optional.ofNullable(context.getSubtotal())
                .orElseGet(() -> Optional.ofNullable(context.getItems())
                        .orElse(Collections.emptyList())
                        .stream()
                        .filter(Objects::nonNull)
                        .map(PricingLineItem::getLineTotal)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .setScale(2, RoundingMode.HALF_UP);

        return PricingBreakdown.builder()
                .subtotal(subtotal)
                .appliedDiscounts(new ArrayList<>())
                .totalDiscount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .finalTotal(subtotal)
                .build();
    }

}
