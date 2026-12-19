package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.PageResponseDto;
import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.service.PromotionService;
import com.csie.proiectmpai.utils.PaginationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class PromotionRestController {
    private final PromotionService promotionService;

    @GetMapping("/promotions")
    public ResponseEntity<PageResponseDto<PromotionDto>> getAllPromotions(
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(promotionService.getAllPromotions(pageable)));
    }

    @GetMapping("/promotions/active")
    public ResponseEntity<PageResponseDto<PromotionDto>> getActivePromotions(
            @PageableDefault(size = PaginationUtils.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ResponseEntity.ok(PageResponseDto.from(promotionService.getActivePromotions(pageable)));
    }
}
