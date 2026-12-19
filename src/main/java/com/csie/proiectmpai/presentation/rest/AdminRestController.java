package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.AuditEventDto;
import com.csie.proiectmpai.model.dto.PageResponseDto;
import com.csie.proiectmpai.model.dto.ProductDto;
import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.model.dto.UserCartDto;
import com.csie.proiectmpai.model.enumtype.AuditEventType;
import com.csie.proiectmpai.model.form.ProductForm;
import com.csie.proiectmpai.model.form.PromotionForm;
import com.csie.proiectmpai.service.AuditService;
import com.csie.proiectmpai.service.CartService;
import com.csie.proiectmpai.service.ProductService;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.utils.PaginationUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/mpai/shop/admin")
@RequiredArgsConstructor
public class AdminRestController {

    private final ProductService productService;
    private final PromotionService promotionService;
    private final AuditService auditService;
    private final CartService cartService;

    @GetMapping("/products")
    public ResponseEntity<PageResponseDto<ProductDto>> getAllProducts(
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(productService.getAllProducts(pageable)));
    }

    @GetMapping("/products/{productId}")
    public ResponseEntity<ProductDto> getProductById(@PathVariable Long productId) {
        return ResponseEntity.ok(productService.getProductById(productId));
    }

    @PostMapping("/products")
    public ResponseEntity<ProductDto> createProduct(@Valid @RequestBody ProductForm form) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(form));
    }

    @PutMapping("/products/{productId}")
    public ResponseEntity<ProductDto> updateProduct(@PathVariable Long productId,
                                                    @Valid @RequestBody ProductForm form) {
        return ResponseEntity.ok(productService.updateProduct(productId, form));
    }

    @DeleteMapping("/products/{productId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long productId) {
        productService.deleteProduct(productId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/promotions")
    public ResponseEntity<PageResponseDto<PromotionDto>> getAllPromotions(
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(promotionService.getAllPromotions(pageable)));
    }

    @GetMapping("/promotions/{promotionId}")
    public ResponseEntity<PromotionDto> getPromotionById(@PathVariable Long promotionId) {
        return ResponseEntity.ok(promotionService.getPromotionById(promotionId));
    }

    @PostMapping("/promotions")
    public ResponseEntity<PromotionDto> createPromotion(@Valid @RequestBody PromotionForm form) {
        return ResponseEntity.status(HttpStatus.CREATED).body(promotionService.createPromotion(form));
    }

    @PutMapping("/promotions/{promotionId}")
    public ResponseEntity<PromotionDto> updatePromotion(@PathVariable Long promotionId,
                                                        @Valid @RequestBody PromotionForm form) {
        return ResponseEntity.ok(promotionService.updatePromotion(promotionId, form));
    }

    @PatchMapping("/promotions/{promotionId}/toggle")
    public ResponseEntity<PromotionDto> togglePromotionActive(@PathVariable Long promotionId) {
        return ResponseEntity.ok(promotionService.toggleActive(promotionId));
    }

    @DeleteMapping("/promotions/{promotionId}")
    public ResponseEntity<Void> deletePromotion(@PathVariable Long promotionId) {
        promotionService.deletePromotion(promotionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/audit")
    public ResponseEntity<PageResponseDto<AuditEventDto>> getAuditEvents(
            @RequestParam(required = false) AuditEventType eventType,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(auditService.getEventsByType(eventType, pageable)));
    }

    @GetMapping("/carts")
    public ResponseEntity<PageResponseDto<UserCartDto>> getCustomerCarts(
            @RequestParam(required = false) Long userId,
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(cartService.getAllCustomerCarts(userId, pageable)));
    }
}
