package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.Promotion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PromotionRepository extends JpaRepository<Promotion,Long>, JpaSpecificationExecutor<Promotion> {

    Page<Promotion> findAllByOrderByPriorityAsc(Pageable pageable);

    List<Promotion> findByActiveTrueOrderByPriorityAscIdAsc();

    Page<Promotion> findByActiveTrueOrderByPriorityAscIdAsc(Pageable pageable);
}
