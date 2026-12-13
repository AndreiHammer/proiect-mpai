package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.audit.AuditAware;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.repository.PromotionRepository;
import com.csie.proiectmpai.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:productspecdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(AuditAware.class)
class SpecificationTest {

    private static final Sort BY_NAME_ASC = Sort.by(Sort.Direction.ASC, "name");
    private static final Sort BY_PRIORITY_ASC = Sort.by(Sort.Direction.ASC, Constants.PROMOTION_FIELD_PRIORITY);

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PromotionRepository promotionRepository;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        promotionRepository.deleteAll();

        productRepository.saveAllAndFlush(List.of(
                Product.builder()
                        .sku("BOOK-001")
                        .name("Clean Code")
                        .description("Guide to maintainable software")
                        .category(ProductCategory.BOOKS)
                        .price(Money.ofRon(new BigDecimal("100.00")))
                        .stockQuantity(15)
                        .build(),
                Product.builder()
                        .sku("ELEC-001")
                        .name("Wireless Headphones")
                        .description(null)
                        .category(ProductCategory.ELECTRONICS)
                        .price(Money.ofRon(new BigDecimal("250.00")))
                        .stockQuantity(0)
                        .build(),
                Product.builder()
                        .sku("ACC-002")
                        .name("Wireless Ergonomic Mouse")
                        .description("Precision optical sensor")
                        .category(ProductCategory.ACCESSORIES)
                        .price(Money.ofRon(new BigDecimal("180.00")))
                        .stockQuantity(5)
                        .build()
        ));

        promotionRepository.saveAllAndFlush(List.of(
                Promotion.builder()
                        .name("Books 2+1")
                        .description("Buy 2 get 1 free on books")
                        .type(PromotionType.BUY_TWO_GET_ONE)
                        .targetCategory(ProductCategory.BOOKS)
                        .priority(1)
                        .bundlePromotion(true)
                        .active(true)
                        .build(),
                Promotion.builder()
                        .name("Electronics 15%")
                        .description("15% off electronics")
                        .type(PromotionType.PERCENTAGE)
                        .targetCategory(ProductCategory.ELECTRONICS)
                        .discountPercentage(new BigDecimal("15.00"))
                        .priority(2)
                        .bundlePromotion(true)
                        .active(true)
                        .build(),
                Promotion.builder()
                        .name("Threshold 50")
                        .description("50 RON off orders >= 300")
                        .type(PromotionType.THRESHOLD)
                        .discountAmount(Money.ofRon(new BigDecimal("50.00")))
                        .minOrderAmount(Money.ofRon(new BigDecimal("300.00")))
                        .priority(3)
                        .bundlePromotion(true)
                        .active(true)
                        .build(),
                Promotion.builder()
                        .name("Inactive Accessories 10%")
                        .description("Inactive promo")
                        .type(PromotionType.PERCENTAGE)
                        .targetCategory(ProductCategory.ACCESSORIES)
                        .discountPercentage(new BigDecimal("10.00"))
                        .priority(4)
                        .bundlePromotion(true)
                        .active(false)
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

    @Test
    void promotionIsActiveFiltersActivePromotionsOnly() {
        List<Promotion> active = promotionRepository.findAll(PromotionSpecification.isActive(), BY_PRIORITY_ASC);
        assertThat(active)
                .extracting(Promotion::getName)
                .containsExactly("Books 2+1", "Electronics 15%", "Threshold 50");
    }

    @Test
    void promotionAppliesToCategoriesIncludesNullTargetCategoryAndHandlesEmptySet() {
        List<Promotion> booksOrCartWide = promotionRepository.findAll(
                PromotionSpecification.appliesToCategories(Set.of(ProductCategory.BOOKS)),
                BY_PRIORITY_ASC);
        assertThat(booksOrCartWide)
                .extracting(Promotion::getName)
                .containsExactly("Books 2+1", "Threshold 50");

        List<Promotion> cartWideOnlyWhenEmpty = promotionRepository.findAll(
                PromotionSpecification.appliesToCategories(Collections.emptySet()),
                BY_PRIORITY_ASC);
        assertThat(cartWideOnlyWhenEmpty)
                .extracting(Promotion::getName)
                .containsExactly("Threshold 50");

        List<Promotion> cartWideOnlyWhenNull = promotionRepository.findAll(
                PromotionSpecification.appliesToCategories(null),
                BY_PRIORITY_ASC);
        assertThat(cartWideOnlyWhenNull)
                .extracting(Promotion::getName)
                .containsExactly("Threshold 50");
    }

    @Test
    void promotionEligibleForSubtotalChecksInclusiveMinimumAndNullSubtotal() {
        List<Promotion> belowThreshold = promotionRepository.findAll(
                PromotionSpecification.eligibleForSubtotal(Money.ofRon(new BigDecimal("299.99"))),
                BY_PRIORITY_ASC);
        assertThat(belowThreshold)
                .extracting(Promotion::getName)
                .containsExactly("Books 2+1", "Electronics 15%", "Inactive Accessories 10%");

        List<Promotion> atThreshold = promotionRepository.findAll(
                PromotionSpecification.eligibleForSubtotal(Money.ofRon(new BigDecimal("300.00"))),
                BY_PRIORITY_ASC);
        assertThat(atThreshold)
                .extracting(Promotion::getName)
                .containsExactly("Books 2+1", "Electronics 15%", "Threshold 50", "Inactive Accessories 10%");

        List<Promotion> differentCurrency = promotionRepository.findAll(
                PromotionSpecification.eligibleForSubtotal(Money.of(new BigDecimal("500.00"), CurrencyCode.EUR)),
                BY_PRIORITY_ASC);
        assertThat(differentCurrency)
                .extracting(Promotion::getName)
                .containsExactly("Books 2+1", "Electronics 15%", "Inactive Accessories 10%");

        List<Promotion> nullSubtotal = promotionRepository.findAll(
                PromotionSpecification.eligibleForSubtotal(null),
                BY_PRIORITY_ASC);
        assertThat(nullSubtotal)
                .extracting(Promotion::getName)
                .containsExactly("Books 2+1", "Electronics 15%", "Inactive Accessories 10%");
    }

    @Test
    void promotionSpecificationsComposeWithAndSortedByPriority() {
        Specification<Promotion> composed = Specification.<Promotion>unrestricted()
                .and(PromotionSpecification.isActive())
                .and(PromotionSpecification.appliesToCategories(Set.of(ProductCategory.BOOKS, ProductCategory.ELECTRONICS)))
                .and(PromotionSpecification.eligibleForSubtotal(Money.ofRon(new BigDecimal("500.00"))));

        List<Promotion> result = promotionRepository.findAll(composed, BY_PRIORITY_ASC);
        assertThat(result)
                .extracting(Promotion::getName)
                .containsExactly("Books 2+1", "Electronics 15%", "Threshold 50");
    }
}
