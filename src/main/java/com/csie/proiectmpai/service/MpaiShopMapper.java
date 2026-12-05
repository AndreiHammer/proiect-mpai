package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class MpaiShopMapper {

    public ProductDto toProductDto(Product product) {

        return ProductDto.builder()
                .id(product.getId())
                .sku(product.getSku())
                .name(product.getName())
                .description(product.getDescription())
                .productCategory(product.getCategory())
                .price(product.getPrice())
                .stockQuantity(product.getStockQuantity())
                .build();
    }
}
