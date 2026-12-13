package com.csie.proiectmpai.model.form;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CatalogFilterForm {
    private ProductCategory category;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private String keyword;
    private boolean inStock;

    public boolean hasActiveFilter() {
        return category != null
                || minPrice != null
                || maxPrice != null
                || (keyword != null && !keyword.isBlank())
                || inStock;
    }
}
