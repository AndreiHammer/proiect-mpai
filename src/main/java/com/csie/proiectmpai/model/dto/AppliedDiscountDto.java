package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.PromotionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppliedDiscountDto {
    private Long promotionId;
    private String promotionName;
    private PromotionType promotionType;
    private MoneyDto discountAmount;
    private String description;
}
