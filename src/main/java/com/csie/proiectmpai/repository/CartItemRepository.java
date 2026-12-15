package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    Optional<CartItem> findByProductId(Long productId);

    @EntityGraph(attributePaths = "product")
    Optional<CartItem> findWithProductById(Long id);

    @EntityGraph(attributePaths = "product")
    List<CartItem> findAllByOrderByIdAsc();

    @Query("SELECT COALESCE(SUM(c.quantity), 0) FROM CartItem c")
    int getTotalQuantity();

    @Modifying
    @Query("DELETE FROM CartItem c WHERE c.id = :id")
    int deleteByIdReturningCount(@Param("id") Long id);
}
