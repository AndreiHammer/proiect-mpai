package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.CustomerOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<CustomerOrder> findWithItemsById(Long id);

    @EntityGraph(attributePaths = "items")
    Optional<CustomerOrder> findWithItemsByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = "items")
    Optional<CustomerOrder> findByOrderNumber(String orderNumber);

    @EntityGraph(attributePaths = "items")
    Optional<CustomerOrder> findByOrderNumberAndUserId(String orderNumber, Long userId);

    @Query(
            value = "SELECT o.id FROM CustomerOrder o ORDER BY o.createdAt DESC, o.id DESC",
            countQuery = "SELECT COUNT(o) FROM CustomerOrder o"
    )
    Page<Long> findOrderIdsPage(Pageable pageable);

    @Query(
            value = "SELECT o.id FROM CustomerOrder o WHERE o.user.id = :userId ORDER BY o.createdAt DESC, o.id DESC",
            countQuery = "SELECT COUNT(o) FROM CustomerOrder o WHERE o.user.id = :userId"
    )
    Page<Long> findOrderIdsPageByUserId(@Param("userId") Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "items")
    List<CustomerOrder> findWithItemsByIdIn(Collection<Long> ids);

    boolean existsByOrderNumber(String orderNumber);
}
