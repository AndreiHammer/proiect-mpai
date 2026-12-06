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
public class PricingContext {
    @Builder.Default
    private List<PricingLineItem> items = new ArrayList<>();
    private BigDecimal subtotal;
}
