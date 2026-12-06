package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.CatalogFilterForm;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.specification.*;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.utils.Constants;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public List<ProductDto> getAllProducts() {
        log.info("Fetching all products from catalog");
        final List<ProductDto> products = productRepository.findAllByOrderByNameAsc().stream()
                .map(mpaiShopMapper::toProductDto)
                .collect(Collectors.toList());
        log.info("Fetched {} product(s) from catalog", products.size());
        return products;
    }

    @Transactional(readOnly = true)
    public ProductDto getProductById(Long productId) {
        log.info("Fetching product by id={}", productId);
        final ProductDto productDto = productRepository.findById(productId)
                .map(mpaiShopMapper::toProductDto)
                .orElseThrow(() -> new EntityNotFoundException("Product not found with id: " + productId));
        log.info("Fetched product id={} (sku={})", productDto.getId(), productDto.getSku());
        return productDto;
    }

    @Transactional(readOnly = true)
    public List<ProductDto> getFilteredProductCatalog(CatalogFilterForm filter) {
        final Specification<Product> finalSpec = applySpecificationRules(filter);

        final List<ProductDto> filteredProducts = productRepository
                .findAll(finalSpec, Sort.by(Sort.Direction.ASC, Constants.PRODUCT_FIELD_NAME))
                .stream()
                .map(mpaiShopMapper::toProductDto)
                .collect(Collectors.toList());

        log.info("Catalog filtering returned {} product(s)", filteredProducts.size());
        return filteredProducts;
    }

    private static Specification<Product> applySpecificationRules(CatalogFilterForm filter) {
        Specification<Product> specification = Specification.unrestricted();
        if (filter == null) {
            log.info("Filtering catalog with chosen filters: NONE (null filter)");
            return specification;
        }

        final List<String> chosenFilters = new ArrayList<>();

        if (filter.getCategory() != null) {
            chosenFilters.add("category=" + filter.getCategory());
            specification = specification.and(ProductSpecification.hasCategory(filter.getCategory()));
        }
        if (filter.getMinPrice() != null || filter.getMaxPrice() != null) {
            chosenFilters.add("priceRange=[" + filter.getMinPrice() + ", " + filter.getMaxPrice() + "]");
            specification = specification.and(ProductSpecification.hasPriceBetween(filter.getMinPrice(), filter.getMaxPrice()));
        }
        if (filter.getKeyword() != null && !filter.getKeyword().isBlank()) {
            chosenFilters.add("keyword='" + filter.getKeyword().trim() + "'");
            specification = specification.and(ProductSpecification.containsKeyword(filter.getKeyword()));
        }
        if (filter.isInStock()) {
            chosenFilters.add("inStock=true");
            specification = specification.and(ProductSpecification.isInStock());
        }

        log.info("Filtering catalog with chosen filters: {}",
                chosenFilters.isEmpty() ? "NONE" : String.join(", ", chosenFilters));
        return specification;
    }

}
