package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BuilderMappingTest {

    private final MpaiShopMapper mapper = new MpaiShopMapper();

    @Test
    void productBuilderAndHasStockWorkAsExpected() {
        Product inStock = Product.builder()
                .id(10L)
                .sku("ACC-001")
                .name("Laptop Backpack")
                .description("Waterproof 16 inch")
                .category(ProductCategory.ACCESSORIES)
                .price(new BigDecimal("160.00"))
                .stockQuantity(9)
                .build();

        assertThat(inStock.hasStock()).isTrue();

        Product zeroStock = Product.builder().stockQuantity(0).build();
        assertThat(zeroStock.hasStock()).isFalse();

        Product nullStock = Product.builder().stockQuantity(null).build();
        assertThat(nullStock.hasStock()).isFalse();
    }

    @Test
    void mapperMapsAllProductFieldsToDto() {
        Product product = Product.builder()
                .id(5L)
                .sku("BOOK-001")
                .name("Clean Code")
                .description("Software craftsmanship")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("100.00"))
                .stockQuantity(15)
                .build();

        ProductDto dto = mapper.toProductDto(product);

        assertThat(dto.getId()).isEqualTo(5L);
        assertThat(dto.getSku()).isEqualTo("BOOK-001");
        assertThat(dto.getName()).isEqualTo("Clean Code");
        assertThat(dto.getDescription()).isEqualTo("Software craftsmanship");
        assertThat(dto.getProductCategory()).isEqualTo(ProductCategory.BOOKS);
        assertThat(dto.getPrice()).isEqualByComparingTo("100.00");
        assertThat(dto.getStockQuantity()).isEqualTo(15);
    }

    @Test
    void mapperHandlesNullIdAndNullDescription() {
        Product product = Product.builder()
                .sku("HOME-001")
                .name("Desk Lamp")
                .category(ProductCategory.HOME)
                .price(new BigDecimal("140.00"))
                .stockQuantity(4)
                .build();

        ProductDto dto = mapper.toProductDto(product);

        assertThat(dto.getId()).isNull();
        assertThat(dto.getDescription()).isNull();
        assertThat(dto.getProductCategory()).isEqualTo(ProductCategory.HOME);
    }
}
