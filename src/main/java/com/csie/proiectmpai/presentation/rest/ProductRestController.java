package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.PageResponseDto;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.form.CatalogFilterForm;
import com.csie.proiectmpai.service.ProductService;
import com.csie.proiectmpai.utils.PaginationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class ProductRestController {
    private final ProductService productService;

    @GetMapping("/products")
    public ResponseEntity<PageResponseDto<ProductDto>> getAllProducts(
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(productService.getAllProducts(pageable)));
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<ProductDto> getProductById(@PathVariable long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @GetMapping("/products/filter")
    public ResponseEntity<PageResponseDto<ProductDto>> getFilteredProducts(
            @RequestParam(required = false) ProductCategory category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) boolean inStock,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        final CatalogFilterForm form = CatalogFilterForm.builder()
                .category(category)
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .keyword(keyword)
                .inStock(inStock)
                .build();

        return ResponseEntity.ok(PageResponseDto.from(productService.getFilteredProductCatalog(form, pageable)));
    }
}
