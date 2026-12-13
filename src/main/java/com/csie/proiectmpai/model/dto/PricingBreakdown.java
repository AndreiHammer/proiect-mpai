package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.valueobject.Money;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PricingBreakdown {
    private Money subtotal;
    @Builder.Default
    private List<AppliedDiscountDto> appliedDiscounts = new ArrayList<>();
    private Money totalDiscount;
    private Money finalTotal;
}
