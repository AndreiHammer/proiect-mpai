package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Page<Product> findAllByOrderByNameAsc(Pageable pageable);

    Optional<Product> findBySkuIgnoreCase(String sku);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Product p
            SET p.stockQuantity = p.stockQuantity - :quantity,
                p.version = p.version + 1
            WHERE p.id = :productId
              AND p.stockQuantity >= :quantity
            """)
    int decrementStockIfAvailable(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Product p
            SET p.stockQuantity = p.stockQuantity + :quantity,
                p.version = p.version + 1
            WHERE p.id = :productId
              AND :quantity > 0
            """)
    int incrementStock(@Param("productId") Long productId, @Param("quantity") int quantity);
}
