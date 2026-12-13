package com.csie.proiectmpai.model.dto;

import com.csie.proiectmpai.model.enumtype.ProductCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductDto {
    private Long id;
    private String sku;
    private String name;
    private String description;
    private ProductCategory productCategory;
    private MoneyDto price;
    private Integer stockQuantity;
}
