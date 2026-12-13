package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.audit.AuditAware;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.valueobject.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:productrepodb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(AuditAware.class)
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Test
    void findAllByOrderByNameAscReturnsProductsSortedByName() {
        Product zeta = Product.builder()
                .sku("HOME-Z")
                .name("Zeta Lamp")
                .category(ProductCategory.HOME)
                .price(Money.ofRon(new BigDecimal("140.00")))
                .stockQuantity(5)
                .build();
        Product alpha = Product.builder()
                .sku("BOOK-A")
                .name("Alpha Book")
                .category(ProductCategory.BOOKS)
                .price(Money.ofRon(new BigDecimal("90.00")))
                .stockQuantity(10)
                .build();
        Product mid = Product.builder()
                .sku("ACC-M")
                .name("Mid Mouse")
                .category(ProductCategory.ACCESSORIES)
                .price(Money.ofRon(new BigDecimal("120.00")))
                .stockQuantity(3)
                .build();

        productRepository.saveAllAndFlush(List.of(zeta, alpha, mid));

        List<Product> products = productRepository.findAllByOrderByNameAsc();

        assertThat(products)
                .extracting(Product::getName)
                .containsExactly("Alpha Book", "Mid Mouse", "Zeta Lamp");
    }

    @Test
    void findBySkuIgnoreCaseFindsExistingProductAndReturnsEmptyWhenMissing() {
        productRepository.saveAndFlush(Product.builder()
                .sku("BOOK-001")
                .name("Clean Code")
                .category(ProductCategory.BOOKS)
                .price(Money.ofRon(new BigDecimal("100.00")))
                .stockQuantity(15)
                .build());

        Optional<Product> lowerCaseMatch = productRepository.findBySkuIgnoreCase("book-001");
        Optional<Product> upperCaseMatch = productRepository.findBySkuIgnoreCase("BOOK-001");
        Optional<Product> missing = productRepository.findBySkuIgnoreCase("DOES-NOT-EXIST");

        assertThat(lowerCaseMatch).isPresent();
        assertThat(lowerCaseMatch.get().getName()).isEqualTo("Clean Code");
        assertThat(upperCaseMatch).isPresent();
        assertThat(missing).isEmpty();
    }

    @Test
    void savePopulatesIdAndBaseEntityAuditFields() {
        Product newProduct = Product.builder()
                .sku("TEST-999")
                .name("Test Mechanical Switch Set")
                .description("Tactile switches")
                .category(ProductCategory.ACCESSORIES)
                .price(Money.ofRon(new BigDecimal("79.99")))
                .stockQuantity(20)
                .build();

        Product saved = productRepository.saveAndFlush(newProduct);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo("MPAI_DB_AUDITOR");
    }
}
