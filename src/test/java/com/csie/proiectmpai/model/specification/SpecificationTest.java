package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class SpecificationTest {

    private Product sampleBookInStock() {
        return Product.builder()
                .id(1L)
                .sku("BOOK-001")
                .name("Clean Code")
                .description("Guide to maintainable software")
                .category(ProductCategory.BOOKS)
                .price(new BigDecimal("100.00"))
                .stockQuantity(15)
                .build();
    }

    private Product sampleElectronicsOutOfStock() {
        return Product.builder()
                .id(2L)
                .sku("ELEC-001")
                .name("Wireless Headphones")
                .description(null)
                .category(ProductCategory.ELECTRONICS)
                .price(new BigDecimal("250.00"))
                .stockQuantity(0)
                .build();
    }

    @Test
    void categorySpecificationMatchesAndHandlesNulls() {
        Product book = sampleBookInStock();
        Product electronics = sampleElectronicsOutOfStock();

        Specification_DP<Product> booksSpec = new ProductCategorySpecification(ProductCategory.BOOKS);
        assertThat(booksSpec.isSatisfiedBy(book)).isTrue();
        assertThat(booksSpec.isSatisfiedBy(electronics)).isFalse();
        assertThat(booksSpec.isSatisfiedBy(null)).isFalse();

        Specification_DP<Product> nullCategorySpec = new ProductCategorySpecification(null);
        assertThat(nullCategorySpec.isSatisfiedBy(book)).isTrue();
        assertThat(nullCategorySpec.isSatisfiedBy(electronics)).isTrue();
    }

    @Test
    void priceRangeSpecificationChecksBoundariesAndNullBounds() {
        Product book = sampleBookInStock();

        assertThat(new ProductPriceRangeSpecification(new BigDecimal("100.00"), new BigDecimal("200.00")).isSatisfiedBy(book)).isTrue();
        assertThat(new ProductPriceRangeSpecification(new BigDecimal("50.00"), new BigDecimal("100.00")).isSatisfiedBy(book)).isTrue();
        assertThat(new ProductPriceRangeSpecification(new BigDecimal("100.01"), new BigDecimal("200.00")).isSatisfiedBy(book)).isFalse();
        assertThat(new ProductPriceRangeSpecification(new BigDecimal("10.00"), new BigDecimal("99.99")).isSatisfiedBy(book)).isFalse();

        assertThat(new ProductPriceRangeSpecification(new BigDecimal("100.00"), null).isSatisfiedBy(book)).isTrue();
        assertThat(new ProductPriceRangeSpecification(null, new BigDecimal("100.00")).isSatisfiedBy(book)).isTrue();
        assertThat(new ProductPriceRangeSpecification(null, null).isSatisfiedBy(book)).isTrue();

        Product noPrice = Product.builder().sku("X").name("No Price").category(ProductCategory.HOME).stockQuantity(1).build();
        assertThat(new ProductPriceRangeSpecification(BigDecimal.ZERO, BigDecimal.TEN).isSatisfiedBy(noPrice)).isFalse();
        assertThat(new ProductPriceRangeSpecification(BigDecimal.ZERO, BigDecimal.TEN).isSatisfiedBy(null)).isFalse();
    }

    @Test
    void keywordSpecificationMatchesNameDescriptionSkuCaseInsensitivelyAndTrims() {
        Product book = sampleBookInStock();
        Product electronics = sampleElectronicsOutOfStock();

        assertThat(new ProductKeywordSpecification("  CLEAN  ").isSatisfiedBy(book)).isTrue();
        assertThat(new ProductKeywordSpecification("Maintainable").isSatisfiedBy(book)).isTrue();
        assertThat(new ProductKeywordSpecification("book-001").isSatisfiedBy(book)).isTrue();
        assertThat(new ProductKeywordSpecification("BOOK-001").isSatisfiedBy(book)).isTrue();
        assertThat(new ProductKeywordSpecification("nonexistent").isSatisfiedBy(book)).isFalse();

        assertThat(new ProductKeywordSpecification("headphones").isSatisfiedBy(electronics)).isTrue();
        assertThat(new ProductKeywordSpecification("missing").isSatisfiedBy(electronics)).isFalse();

        assertThat(new ProductKeywordSpecification(null).isSatisfiedBy(book)).isTrue();
        assertThat(new ProductKeywordSpecification("   ").isSatisfiedBy(book)).isTrue();
        assertThat(new ProductKeywordSpecification("clean").isSatisfiedBy(null)).isFalse();
    }

    @Test
    void inStockSpecificationChecksPositiveQuantityAndNullSafety() {
        ProductInStockSpecification spec = new ProductInStockSpecification();

        assertThat(spec.isSatisfiedBy(sampleBookInStock())).isTrue();
        assertThat(spec.isSatisfiedBy(sampleElectronicsOutOfStock())).isFalse();

        Product nullStock = Product.builder().sku("X").name("Null Stock").category(ProductCategory.HOME).price(BigDecimal.TEN).build();
        assertThat(spec.isSatisfiedBy(nullStock)).isFalse();
        assertThat(spec.isSatisfiedBy(null)).isFalse();
    }

    @Test
    void specificationCombinatorsComposeWithAndOrNotAndAlwaysTrue() {
        Product book = sampleBookInStock();
        Product electronics = sampleElectronicsOutOfStock();

        Specification_DP<Product> booksInStock = new ProductCategorySpecification(ProductCategory.BOOKS)
                .and(new ProductInStockSpecification());
        assertThat(booksInStock.isSatisfiedBy(book)).isTrue();
        assertThat(booksInStock.isSatisfiedBy(electronics)).isFalse();

        Specification_DP<Product> booksOrElectronics = new ProductCategorySpecification(ProductCategory.BOOKS)
                .or(new ProductCategorySpecification(ProductCategory.ELECTRONICS));
        assertThat(booksOrElectronics.isSatisfiedBy(book)).isTrue();
        assertThat(booksOrElectronics.isSatisfiedBy(electronics)).isTrue();

        Specification_DP<Product> notInStock = new ProductInStockSpecification().not();
        assertThat(notInStock.isSatisfiedBy(book)).isFalse();
        assertThat(notInStock.isSatisfiedBy(electronics)).isTrue();

        Specification_DP<Product> alwaysTrue = Specification_DP.alwaysTrue();
        assertThat(alwaysTrue.isSatisfiedBy(book)).isTrue();
        assertThat(alwaysTrue.isSatisfiedBy(electronics)).isTrue();
    }
}
