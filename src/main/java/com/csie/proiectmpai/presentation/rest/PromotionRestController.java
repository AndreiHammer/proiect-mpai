package com.csie.proiectmpai.presentation.rest;

import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.service.PromotionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/mpai/shop")
@RequiredArgsConstructor
public class PromotionRestController {
    private final PromotionService promotionService;

    @GetMapping("/promotions")
    public ResponseEntity<List<PromotionDto>> getAllPromotions() {
        return ResponseEntity.ok(promotionService.getAllPromotions());
    }

    @GetMapping("/promotions/active")
    public ResponseEntity<List<PromotionDto>> getActivePromotions() {
        return ResponseEntity.ok(promotionService.getActivePromotions());
    }
}
