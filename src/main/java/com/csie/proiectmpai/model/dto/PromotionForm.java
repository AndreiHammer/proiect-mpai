package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromotionForm {

    private Long id;

    @NotBlank(message = "Promotion name is required")
    @Size(max = 150, message = "Promotion name must be at most 150 characters")
    private String name;

    @Size(max = 500, message = "Description must be at most 500 characters")
    private String description;

    @NotNull(message = "Promotion type is required")
    private PromotionType type;

    private ProductCategory targetCategory;

    @DecimalMin(value = "0.00", message = "Discount value cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Discount value must have at most 10 integer digits and 2 decimals")
    private BigDecimal discountValue;

    @DecimalMin(value = "0.00", message = "Minimum order amount cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Minimum order amount must have at most 10 integer digits and 2 decimals")
    private BigDecimal minOrderAmount;

    @NotNull(message = "Priority is required")
    @Min(value = 0, message = "Priority cannot be negative")
    private Integer priority;

    @Builder.Default
    private boolean bundlePromotion = true;

    @Builder.Default
    private boolean active = true;

    @AssertTrue(message = "Discount value must be > 0 (and <= 100 for percentage promotions)")
    public boolean isDiscountValueValidForType() {
        if (type == null || type == PromotionType.BUY_TWO_GET_ONE) {
            return true;
        }
        if (discountValue == null || discountValue.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        if (type == PromotionType.PERCENTAGE) {
            return discountValue.compareTo(new BigDecimal("100.00")) <= 0;
        }
        return true;
    }

    @AssertTrue(message = "Minimum order amount must be greater than 0 for threshold promotions")
    public boolean isMinOrderAmountValidForThreshold() {
        if (type != PromotionType.THRESHOLD) {
            return true;
        }
        return minOrderAmount != null && minOrderAmount.compareTo(BigDecimal.ZERO) > 0;
    }
}
