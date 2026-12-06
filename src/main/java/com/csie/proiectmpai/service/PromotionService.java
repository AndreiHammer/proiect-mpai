package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.specification.PromotionSpecification;
import com.csie.proiectmpai.repository.PromotionRepository;
import com.csie.proiectmpai.service.promotion.BaseCartPricing;
import com.csie.proiectmpai.service.promotion.CartPricing;
import com.csie.proiectmpai.service.promotion.factory.PromotionFactoryProvider;
import com.csie.proiectmpai.utils.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class PromotionService {
    private final PromotionRepository promotionRepository;
    private final PromotionFactoryProvider promotionFactoryProvider;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public List<PromotionDto> getActivePromotions() {
        log.info("Fetching active promotions");
        final List<PromotionDto> activePromotions = promotionRepository
                .findByActiveTrueOrderByPriorityAsc().stream()
                .map(mpaiShopMapper::toPromotionDto)
                .collect(Collectors.toList());

        log.info("Fetched {} active promotions from DB", activePromotions.size());
        return activePromotions;
    }

    @Transactional(readOnly = true)
    public List<PromotionDto> getAllPromotions() {
        log.info("Fetching all promotions");
        final List<PromotionDto> promotions = promotionRepository
                .findAllByOrderByPriorityAsc().stream()
                .map(mpaiShopMapper::toPromotionDto)
                .collect(Collectors.toList());

        log.info("Fetched {} promotions from DB", promotions.size());
        return promotions;
    }

    @Transactional(readOnly = true)
    public PricingBreakdown calculatePricing(PricingContext context) {
        CartPricing pricingChain = new BaseCartPricing();

        if (context == null || context.getItems() == null || context.getItems().isEmpty()) {
            return pricingChain.calculate(PricingContext.builder().build());
        }
        PricingBreakdown currentBreakdown = pricingChain.calculate(context);

        final Set<ProductCategory> cartCategories = Optional.of(context)
                .map(PricingContext::getItems)
                .orElse(Collections.emptyList())
                .stream()
                .filter(Objects::nonNull)
                .map(PricingLineItem::getCategory)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        final Specification<Promotion> specification = Specification.<Promotion>unrestricted()
                .and(PromotionSpecification.isActive())
                .and(PromotionSpecification.appliesToCategories(cartCategories))
                .and(PromotionSpecification.eligibleForSubtotal(currentBreakdown.getSubtotal()));

        List<Promotion> eligiblePromotions = promotionRepository
                .findAll(specification, Sort.by(Sort.Direction.ASC, Constants.PROMOTION_FIELD_PRIORITY));

        log.info("Evaluating promotions via JPA Specification: categories={}, initialSubtotal={}, eligibleCount={}",
                cartCategories, currentBreakdown.getSubtotal(), eligiblePromotions.size());

        boolean hasAppliedPromotion = false;
        for (Promotion promotion : eligiblePromotions) {
            if (!promotion.isBundlePromotion() && hasAppliedPromotion) {
                log.info("Skipping exclusive promotion '{}' (priority={}) because a higher-priority promotion already applied",
                        promotion.getName(), promotion.getPriority());
                continue; // skip exclusive promotion if a higher-priority promotion already applied
            }

            CartPricing candidateChain = promotionFactoryProvider.createDecorator(pricingChain, promotion);
            PricingBreakdown candidateBreakdown = candidateChain.calculate(context);

            boolean applied = candidateBreakdown.getAppliedDiscounts().size()
                    > currentBreakdown.getAppliedDiscounts().size();

            if (applied) {
                var latestDiscount = candidateBreakdown.getAppliedDiscounts()
                        .getLast();
                log.info("Applied {} decorator for promotion '{}' (priority={}, bundle={}): -{} RON -> runningTotal={}",
                        promotion.getType(), promotion.getName(), promotion.getPriority(),
                        promotion.isBundlePromotion(), latestDiscount.getDiscountAmount(),
                        candidateBreakdown.getFinalTotal());

                pricingChain = candidateChain;
                currentBreakdown = candidateBreakdown;
                hasAppliedPromotion = true;

                if (!promotion.isBundlePromotion()) {
                    log.info("Stopping promotion stacking because '{}' is exclusive (isBundlePromotion=false)",
                            promotion.getName());
                    break; // exclusive promotion was first to apply -> stop stacking
                }
            } else {
                log.info("Promotion '{}' (type={}, priority={}) produced 0.00 discount for current cart state; not applied",
                        promotion.getName(), promotion.getType(), promotion.getPriority());
            }
        }

        log.info("Pricing complete: subtotal={}, appliedDiscounts={}, totalDiscount={}, finalTotal={}",
                currentBreakdown.getSubtotal(), currentBreakdown.getAppliedDiscounts().size(),
                currentBreakdown.getTotalDiscount(), currentBreakdown.getFinalTotal());

        return currentBreakdown;
    }
}
