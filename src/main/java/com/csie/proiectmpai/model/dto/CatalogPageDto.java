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
    @Builder.Default
    private PageResponseDto<ProductDto> productPage = PageResponseDto.from(null);
    private ProductCategory[] categories;
    private boolean hasActiveFilter;
    @Builder.Default
    private List<PromotionDto> activePromotions = new ArrayList<>();

    public List<ProductDto> getProducts() {
        return productPage != null ? productPage.getContent() : List.of();
    }
}
