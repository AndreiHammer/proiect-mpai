package com.csie.proiectmpai.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PricingBreakdown {
    private BigDecimal subtotal;
    @Builder.Default
    private List<AppliedDiscountDto> appliedDiscounts = new ArrayList<>();
    private BigDecimal totalDiscount;
    private BigDecimal finalTotal;
}
