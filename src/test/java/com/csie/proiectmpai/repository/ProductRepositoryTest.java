package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.audit.AuditAware;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.valueobject.Money;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:productrepodb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.liquibase.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(AuditAware.class)
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private EntityManager entityManager;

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

        List<Product> products = productRepository.findAllByOrderByNameAsc(PageRequest.of(0, 20)).getContent();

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

    @Test
    void updatingStaleProductThrowsOptimisticLockingFailureException() {
        Product saved = productRepository.saveAndFlush(Product.builder()
                .sku("LOCK-001")
                .name("Concurrent Test Product")
                .category(ProductCategory.ELECTRONICS)
                .price(Money.ofRon(new BigDecimal("250.00")))
                .stockQuantity(10)
                .build());
        assertThat(saved.getVersion()).isEqualTo(0L);

        entityManager.detach(saved);

        Product fresh = productRepository.findById(saved.getId()).orElseThrow();
        fresh.setStockQuantity(8);
        Product updated = productRepository.saveAndFlush(fresh);
        assertThat(updated.getVersion()).isEqualTo(1L);

        entityManager.clear();

        saved.setStockQuantity(9);
        assertThatThrownBy(() -> productRepository.saveAndFlush(saved))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void decrementStockIfAvailableUpdatesAtomicallyAndRejectsInsufficientStock() {
        Product saved = productRepository.saveAndFlush(Product.builder()
                .sku("ATOMIC-001")
                .name("Atomic Stock Product")
                .category(ProductCategory.ELECTRONICS)
                .price(Money.ofRon(new BigDecimal("199.00")))
                .stockQuantity(5)
                .build());
        assertThat(saved.getVersion()).isEqualTo(0L);

        int firstUpdate = productRepository.decrementStockIfAvailable(saved.getId(), 3);
        assertThat(firstUpdate).isEqualTo(1);

        Product afterFirst = productRepository.findById(saved.getId()).orElseThrow();
        assertThat(afterFirst.getStockQuantity()).isEqualTo(2);
        assertThat(afterFirst.getVersion()).isEqualTo(1L);

        int secondUpdate = productRepository.decrementStockIfAvailable(saved.getId(), 3);
        assertThat(secondUpdate).isEqualTo(0);

        Product afterSecond = productRepository.findById(saved.getId()).orElseThrow();
        assertThat(afterSecond.getStockQuantity()).isEqualTo(2);
        assertThat(afterSecond.getVersion()).isEqualTo(1L);
    }

    @Test
    void incrementStockUpdatesAtomicallyAndReturnsZeroForMissingOrNonPositiveQuantity() {
        Product saved = productRepository.saveAndFlush(Product.builder()
                .sku("ATOMIC-INC-001")
                .name("Atomic Increment Product")
                .category(ProductCategory.ELECTRONICS)
                .price(Money.ofRon(new BigDecimal("199.00")))
                .stockQuantity(5)
                .build());
        assertThat(saved.getVersion()).isEqualTo(0L);

        int updated = productRepository.incrementStock(saved.getId(), 3);
        assertThat(updated).isEqualTo(1);

        Product reloaded = productRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getStockQuantity()).isEqualTo(8);
        assertThat(reloaded.getVersion()).isEqualTo(1L);

        assertThat(productRepository.incrementStock(saved.getId(), 0)).isEqualTo(0);
        Product afterZero = productRepository.findById(saved.getId()).orElseThrow();
        assertThat(afterZero.getStockQuantity()).isEqualTo(8);
        assertThat(afterZero.getVersion()).isEqualTo(1L);

        assertThat(productRepository.incrementStock(999999L, 2)).isEqualTo(0);
    }
}
