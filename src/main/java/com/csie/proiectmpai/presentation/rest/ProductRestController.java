package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.form.CatalogFilterForm;
import com.csie.proiectmpai.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class ProductRestController {
    private final ProductService productService;

    @GetMapping("/products")
    public ResponseEntity<List<ProductDto>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<ProductDto> getProductById(@PathVariable long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @GetMapping("/products/filter")
    public ResponseEntity<List<ProductDto>> getFilteredProducts(@RequestParam(required = false) ProductCategory category,
                                                                @RequestParam(required = false) BigDecimal minPrice,
                                                                @RequestParam(required = false) BigDecimal maxPrice,
                                                                @RequestParam(required = false) String keyword,
                                                                @RequestParam(required = false) boolean inStock) {
        final CatalogFilterForm form = CatalogFilterForm.builder()
                .category(category)
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .keyword(keyword)
                .inStock(inStock)
                .build();

        return ResponseEntity.ok(productService.getFilteredProductCatalog(form));
    }
}
