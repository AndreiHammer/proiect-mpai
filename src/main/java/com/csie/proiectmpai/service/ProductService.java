package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.form.CatalogFilterForm;
import com.csie.proiectmpai.model.form.ProductForm;
import com.csie.proiectmpai.model.specification.*;
import com.csie.proiectmpai.repository.ProductRepository;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import com.csie.proiectmpai.utils.Constants;
import com.csie.proiectmpai.utils.PaginationUtils;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static com.csie.proiectmpai.utils.ShopUtils.toRonOrNull;
import static com.csie.proiectmpai.utils.ShopUtils.trimOrNull;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public Page<ProductDto> getAllProducts(Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<ProductDto> products = productRepository
                .findAllByOrderByNameAsc(normalized)
                .map(mpaiShopMapper::toProductDto);
        log.debug("Fetched page {} ({} of {} product(s)) from catalog",
                products.getNumber(), products.getNumberOfElements(), products.getTotalElements());
        return products;
    }

    @Transactional(readOnly = true)
    public ProductDto getProductById(Long productId) {
        final Product product = findProductOrThrow(productId);
        final ProductDto productDto = mpaiShopMapper.toProductDto(product);
        log.info("Fetched product id={} (sku={})", productDto.getId(), productDto.getSku());
        return productDto;
    }

    @Transactional(readOnly = true)
    public Page<ProductDto> getFilteredProductCatalog(CatalogFilterForm filter, Pageable pageable) {
        final Specification<Product> finalSpec = applySpecificationRules(filter);
        final Pageable sortedPageable = PaginationUtils.withSort(
                pageable, Sort.by(Sort.Direction.ASC, Constants.PRODUCT_FIELD_NAME));

        final Page<ProductDto> filteredProducts = productRepository
                .findAll(finalSpec, sortedPageable)
                .map(mpaiShopMapper::toProductDto);

        log.debug("Catalog filtering returned page {} ({} of {} product(s))",
                filteredProducts.getNumber(), filteredProducts.getNumberOfElements(),
                filteredProducts.getTotalElements());
        return filteredProducts;
    }

    @Transactional
    public ProductDto createProduct(ProductForm productForm) {
        final String sku = trimOrNull(productForm.getSku());
        ensureUniqueSku(sku, null);

        final Product savedProduct;
        try {
            savedProduct = productRepository.saveAndFlush(mpaiShopMapper.toProduct(productForm));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A product with SKU '" + sku + "' already exists", ex);
        }
        log.info("Created product id={} (sku={})", savedProduct.getId(), savedProduct.getSku());

        return mpaiShopMapper.toProductDto(savedProduct);
    }

    @Transactional
    public ProductDto updateProduct(Long productId, ProductForm productForm) {
        final Product foundProduct = findProductOrThrow(productId);
        final String sku = trimOrNull(productForm.getSku());
        ensureUniqueSku(sku, productId);

        foundProduct.setSku(sku);
        foundProduct.setName(trimOrNull(productForm.getName()));
        foundProduct.setDescription(trimOrNull(productForm.getDescription()));
        foundProduct.setCategory(productForm.getCategory());
        foundProduct.setPrice(toRonOrNull(productForm.getPrice()));
        foundProduct.setStockQuantity(productForm.getStockQuantity());

        final Product updatedProduct;
        try {
            updatedProduct = productRepository.saveAndFlush(foundProduct);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A product with SKU '" + sku + "' already exists", ex);
        }
        log.info("Updated product id={} (sku={})", updatedProduct.getId(), updatedProduct.getSku());

        return mpaiShopMapper.toProductDto(updatedProduct);
    }

    @Transactional
    public void deleteProduct(Long productId) {
        final Product foundProduct = findProductOrThrow(productId);
        productRepository.delete(foundProduct);
        log.info("Deleted product id={} (sku={})", foundProduct.getId(), foundProduct.getSku());
    }

    private Product findProductOrThrow(Long productId) {
        log.info("Fetching product by id={}", productId);
        return productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException("Product not found with id: " + productId));
    }

    private void ensureUniqueSku(String sku, Long excludedProductId) {
        productRepository.findBySkuIgnoreCase(sku).ifPresent(existing -> {
            if (!existing.getId().equals(excludedProductId)) {
                throw new DuplicateResourceException("A product with SKU '" + sku + "' already exists");
            }
        });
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
