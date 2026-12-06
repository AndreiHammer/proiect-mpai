package com.csie.proiectmpai.service.promotion;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;

public interface CartPricing {
    PricingBreakdown calculate(PricingContext context);
}
