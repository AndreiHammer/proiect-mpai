package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

    @EntityGraph(attributePaths = "product")
    Optional<CartItem> findWithProductByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = "product")
    List<CartItem> findAllByUserIdOrderByIdAsc(Long userId);

    @EntityGraph(attributePaths = {"user", "product"})
    List<CartItem> findAllByUserIdInOrderByUserIdAscIdAsc(Collection<Long> userIds);

    @Query("SELECT COALESCE(SUM(c.quantity), 0) FROM CartItem c WHERE c.user.id = :userId")
    int getTotalQuantityByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM CartItem c WHERE c.id = :id AND c.user.id = :userId")
    int deleteByIdAndUserIdReturningCount(@Param("id") Long id, @Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM CartItem c WHERE c.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
