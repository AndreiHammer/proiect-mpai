package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.CatalogFilterForm;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.repository.ProductRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    private ProductService productService;

    private Product cleanCode;
    private Product headphones;
    private Product outOfStockMouse;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, new MpaiShopMapper());

        cleanCode = Product.builder()
                .id(1L)
                .sku("BOOK-001")
                .name("Clean Code")
                .description("Maintainable software guide")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("100.00"))
                .stockQuantity(15)
                .build();

        headphones = Product.builder()
                .id(2L)
                .sku("ELEC-001")
                .name("Wireless Headphones")
                .description("Active noise cancellation")
                .category(ProductCategory.ELECTRONICS)
                .price(new BigDecimal("200.00"))
                .stockQuantity(8)
                .build();

        outOfStockMouse = Product.builder()
                .id(3L)
                .sku("ACC-002")
                .name("Wireless Ergonomic Mouse")
                .description("Precision optical sensor")
                .category(ProductCategory.ACCESSORIES)
                .price(new BigDecimal("180.00"))
                .stockQuantity(0)
                .build();
    }

    @Test
    void getAllProductsMapsAndPreservesOrder() {
        when(productRepository.findAllByOrderByNameAsc()).thenReturn(List.of(cleanCode, headphones, outOfStockMouse));

        List<ProductDto> result = productService.getAllProducts();

        assertThat(result)
                .extracting(ProductDto::getSku)
                .containsExactly("BOOK-001", "ELEC-001", "ACC-002");
    }

    @Test
    void getProductByIdReturnsMappedDtoOrThrowsEntityNotFoundException() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(cleanCode));
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        ProductDto dto = productService.getProductById(1L);
        assertThat(dto.getSku()).isEqualTo("BOOK-001");
        assertThat(dto.getProductCategory()).isEqualTo(ProductCategory.BOOKS);

        assertThatThrownBy(() -> productService.getProductById(99L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getFilteredProductCatalogHandlesNullAndEmptyFilters() {
        when(productRepository.findAllByOrderByNameAsc()).thenReturn(List.of(cleanCode, headphones, outOfStockMouse));

        assertThat(productService.getFilteredProductCatalog(null)).hasSize(3);
        assertThat(productService.getFilteredProductCatalog(new CatalogFilterForm())).hasSize(3);
    }

    @Test
    void getFilteredProductCatalogAppliesCategoryPriceKeywordAndInStockFilters() {
        when(productRepository.findAllByOrderByNameAsc()).thenReturn(List.of(cleanCode, headphones, outOfStockMouse));

        CatalogFilterForm byCategory = CatalogFilterForm.builder()
                .category(ProductCategory.BOOKS)
                .build();
        assertThat(productService.getFilteredProductCatalog(byCategory))
                .extracting(ProductDto::getSku)
                .containsExactly("BOOK-001");

        CatalogFilterForm byPriceRange = CatalogFilterForm.builder()
                .minPrice(new BigDecimal("150.00"))
                .maxPrice(new BigDecimal("200.00"))
                .build();
        assertThat(productService.getFilteredProductCatalog(byPriceRange))
                .extracting(ProductDto::getSku)
                .containsExactly("ELEC-001", "ACC-002");

        CatalogFilterForm byKeywordAndInStock = CatalogFilterForm.builder()
                .keyword("  WIRELESS  ")
                .inStock(true)
                .build();
        assertThat(productService.getFilteredProductCatalog(byKeywordAndInStock))
                .extracting(ProductDto::getSku)
                .containsExactly("ELEC-001");
    }
}
