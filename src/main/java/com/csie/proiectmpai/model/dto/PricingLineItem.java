package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PricingLineItem {
    private Long productId;
    private String productName;
    private ProductCategory category;
    private BigDecimal unitPrice;
    private Integer quantity;
    private BigDecimal lineTotal;
}
