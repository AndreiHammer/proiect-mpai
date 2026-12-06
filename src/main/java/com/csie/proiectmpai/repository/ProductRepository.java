package com.csie.proiectmpai.repository;

import com.csie.proiectmpai.model.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    List<Product> findAllByOrderByNameAsc();

    Optional<Product> findBySkuIgnoreCase(String sku);
}
