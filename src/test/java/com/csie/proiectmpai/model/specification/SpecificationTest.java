package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.audit.AuditAware;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:productspecdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(AuditAware.class)
class SpecificationTest {

    private static final Sort BY_NAME_ASC = Sort.by(Sort.Direction.ASC, "name");

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        productRepository.saveAllAndFlush(List.of(
                Product.builder()
                        .sku("BOOK-001")
                        .name("Clean Code")
                        .description("Guide to maintainable software")
                        .category(ProductCategory.BOOKS)
                        .price(new BigDecimal("100.00"))
                        .stockQuantity(15)
                        .build(),
                Product.builder()
                        .sku("ELEC-001")
                        .name("Wireless Headphones")
                        .description(null)
                        .category(ProductCategory.ELECTRONICS)
                        .price(new BigDecimal("250.00"))
                        .stockQuantity(0)
                        .build(),
                Product.builder()
                        .sku("ACC-002")
                        .name("Wireless Ergonomic Mouse")
                        .description("Precision optical sensor")
                        .category(ProductCategory.ACCESSORIES)
                        .price(new BigDecimal("180.00"))
                        .stockQuantity(5)
                        .build()
        ));
    }

    @Test
    void hasCategoryMatchesSelectedCategoryAndHandlesNull() {
        List<Product> books = productRepository.findAll(ProductSpecification.hasCategory(ProductCategory.BOOKS), BY_NAME_ASC);
        assertThat(books).extracting(Product::getSku).containsExactly("BOOK-001");

        List<Product> all = productRepository.findAll(ProductSpecification.hasCategory(null), BY_NAME_ASC);
        assertThat(all).extracting(Product::getSku).containsExactly("BOOK-001", "ACC-002", "ELEC-001");
    }

    @Test
    void hasPriceBetweenChecksInclusiveBoundariesAndNullBounds() {
        assertThat(productRepository.findAll(
                ProductSpecification.hasPriceBetween(new BigDecimal("100.00"), new BigDecimal("200.00")), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001", "ACC-002");

        assertThat(productRepository.findAll(
                ProductSpecification.hasPriceBetween(new BigDecimal("100.00"), new BigDecimal("100.00")), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001");

        assertThat(productRepository.findAll(
                ProductSpecification.hasPriceBetween(new BigDecimal("100.01"), new BigDecimal("179.99")), BY_NAME_ASC))
                .isEmpty();

        assertThat(productRepository.findAll(
                ProductSpecification.hasPriceBetween(new BigDecimal("180.00"), null), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("ACC-002", "ELEC-001");

        assertThat(productRepository.findAll(
                ProductSpecification.hasPriceBetween(null, new BigDecimal("100.00")), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001");

        assertThat(productRepository.findAll(
                ProductSpecification.hasPriceBetween(null, null), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001", "ACC-002", "ELEC-001");
    }

    @Test
    void containsKeywordMatchesNameDescriptionSkuCaseInsensitivelyAndHandlesNulls() {
        assertThat(productRepository.findAll(ProductSpecification.containsKeyword("  CLEAN  "), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001");

        assertThat(productRepository.findAll(ProductSpecification.containsKeyword("Maintainable"), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001");

        assertThat(productRepository.findAll(ProductSpecification.containsKeyword("book-001"), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001");

        assertThat(productRepository.findAll(ProductSpecification.containsKeyword("BOOK-001"), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001");

        assertThat(productRepository.findAll(ProductSpecification.containsKeyword("headphones"), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("ELEC-001");

        assertThat(productRepository.findAll(ProductSpecification.containsKeyword("nonexistent"), BY_NAME_ASC))
                .isEmpty();

        assertThat(productRepository.findAll(ProductSpecification.containsKeyword(null), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001", "ACC-002", "ELEC-001");

        assertThat(productRepository.findAll(ProductSpecification.containsKeyword("   "), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001", "ACC-002", "ELEC-001");
    }

    @Test
    void isInStockFiltersPositiveStockQuantityOnly() {
        assertThat(productRepository.findAll(ProductSpecification.isInStock(), BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001", "ACC-002");
    }

    @Test
    void specificationCombinatorsComposeWithAndOrNotAndUnrestrictedSortedByName() {
        Specification<Product> wirelessInStock = ProductSpecification.containsKeyword("wireless")
                .and(ProductSpecification.isInStock());
        assertThat(productRepository.findAll(wirelessInStock, BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("ACC-002");

        Specification<Product> booksOrElectronics = ProductSpecification.hasCategory(ProductCategory.BOOKS)
                .or(ProductSpecification.hasCategory(ProductCategory.ELECTRONICS));
        assertThat(productRepository.findAll(booksOrElectronics, BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001", "ELEC-001");

        Specification<Product> notInStock = Specification.not(ProductSpecification.isInStock());
        assertThat(productRepository.findAll(notInStock, BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("ELEC-001");

        Specification<Product> unrestricted = Specification.unrestricted();
        assertThat(productRepository.findAll(unrestricted, BY_NAME_ASC))
                .extracting(Product::getSku)
                .containsExactly("BOOK-001", "ACC-002", "ELEC-001");
    }
}
