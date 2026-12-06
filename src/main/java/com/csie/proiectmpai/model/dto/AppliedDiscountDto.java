package com.csie.proiectmpai.model.dto;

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
public class AppliedDiscountDto {
    private Long promotionId;
    private String promotionName;
    private PromotionType promotionType;
    private BigDecimal discountAmount;
    private String description;
}
