package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class CatalogPageDto {
    private List<ProductDto> products;
    private ProductCategory[] categories;
    private boolean hasActiveFilter;
    @Builder.Default
    private List<PromotionDto> activePromotions = new ArrayList<>();
}
