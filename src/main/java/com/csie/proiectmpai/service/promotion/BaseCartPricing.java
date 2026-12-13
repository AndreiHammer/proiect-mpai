package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.valueobject.Money;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;

public class BaseCartPricing implements CartPricing {

    @Override
    public PricingBreakdown calculate(PricingContext context) {

        final Money subtotal = Optional.ofNullable(context.getSubtotal())
                .orElseGet(() -> Optional.ofNullable(context.getItems())
                        .orElse(Collections.emptyList())
                        .stream()
                        .filter(Objects::nonNull)
                        .map(PricingLineItem::getLineTotal)
                        .filter(Objects::nonNull)
                        .reduce(Money::add)
                        .orElseGet(Money::zeroRon));

        return PricingBreakdown.builder()
                .subtotal(subtotal)
                .appliedDiscounts(new ArrayList<>())
                .totalDiscount(Money.zero(subtotal.getCurrencyCode()))
                .finalTotal(subtotal)
                .build();
    }

}
