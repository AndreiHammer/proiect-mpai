package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromotionDto {
    private Long id;
    private String name;
    private String description;
    private PromotionType type;
    private ProductCategory targetCategory;
    private BigDecimal discountPercentage;
    private MoneyDto discountAmount;
    private MoneyDto minOrderAmount;
    private Integer priority;
    private boolean bundlePromotion;
    private boolean active;
}
