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

import java.math.BigDecimal;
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
        final CartPricing basePricing = new BaseCartPricing();

        if (isEmptyContext(context)) {
            return basePricing.calculate(PricingContext.builder().build());
        }

        final PricingBreakdown initialBreakdown = basePricing.calculate(context);

        final Set<ProductCategory> cartCategories = extractCartCategories(context);

        final List<Promotion> eligiblePromotions = findEligiblePromotions(
                cartCategories, initialBreakdown.getSubtotal());

        final PricingBreakdown finalBreakdown = applyPromotions(
                context, basePricing, initialBreakdown, eligiblePromotions);

        log.info("Pricing complete: subtotal={}, appliedDiscounts={}, totalDiscount={}, finalTotal={}",
                finalBreakdown.getSubtotal(), finalBreakdown.getAppliedDiscounts().size(),
                finalBreakdown.getTotalDiscount(), finalBreakdown.getFinalTotal());

        return finalBreakdown;
    }

    private boolean isEmptyContext(PricingContext context) {
        return context == null || context.getItems() == null || context.getItems().isEmpty();
    }

    private Set<ProductCategory> extractCartCategories(PricingContext context) {
        return Optional.ofNullable(context)
                .map(PricingContext::getItems)
                .orElse(Collections.emptyList())
                .stream()
                .filter(Objects::nonNull)
                .map(PricingLineItem::getCategory)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private List<Promotion> findEligiblePromotions(Set<ProductCategory> cartCategories, BigDecimal subtotal) {
        final Specification<Promotion> specification = Specification.<Promotion>unrestricted()
                .and(PromotionSpecification.isActive())
                .and(PromotionSpecification.appliesToCategories(cartCategories))
                .and(PromotionSpecification.eligibleForSubtotal(subtotal));

        final List<Promotion> eligiblePromotions = promotionRepository
                .findAll(specification, Sort.by(Sort.Direction.ASC, Constants.PROMOTION_FIELD_PRIORITY));

        log.info("Evaluating promotions via JPA Specification: categories={}, initialSubtotal={}, eligibleCount={}",
                cartCategories, subtotal, eligiblePromotions.size());

        return eligiblePromotions;
    }

    private PricingBreakdown applyPromotions(
            PricingContext context,
            CartPricing basePricing,
            PricingBreakdown initialBreakdown,
            List<Promotion> eligiblePromotions) {

        CartPricing pricingChain = basePricing;
        PricingBreakdown currentBreakdown = initialBreakdown;
        boolean hasAppliedPromotion = false;

        for (Promotion promotion : eligiblePromotions) {
            if (shouldSkipExclusivePromotion(promotion, hasAppliedPromotion)) {
                continue;
            }

            final PromotionAttempt attempt = tryApplyPromotion(context, pricingChain, currentBreakdown, promotion);
            if (!attempt.applied()) {
                continue;
            }

            pricingChain = attempt.chain();
            currentBreakdown = attempt.breakdown();
            hasAppliedPromotion = true;

            if (!promotion.isBundlePromotion()) {
                log.info("Stopping promotion stacking because '{}' is exclusive (isBundlePromotion=false)",
                        promotion.getName());
                break;
            }
        }

        return currentBreakdown;
    }

    private boolean shouldSkipExclusivePromotion(Promotion promotion, boolean hasAppliedPromotion) {
        if (!promotion.isBundlePromotion() && hasAppliedPromotion) {
            log.info("Skipping exclusive promotion '{}' (priority={}) because a higher-priority promotion already applied",
                    promotion.getName(), promotion.getPriority());
            return true;
        }
        return false;
    }

    private PromotionAttempt tryApplyPromotion(
            PricingContext context,
            CartPricing currentChain,
            PricingBreakdown currentBreakdown,
            Promotion promotion) {
        final CartPricing candidateChain = promotionFactoryProvider.createDecorator(currentChain, promotion);
        final PricingBreakdown candidateBreakdown = candidateChain.calculate(context);

        final boolean applied = candidateBreakdown.getAppliedDiscounts().size()
                > currentBreakdown.getAppliedDiscounts().size();

        if (applied) {
            final var latestDiscount = candidateBreakdown.getAppliedDiscounts().getLast();
            log.info("Applied {} decorator for promotion '{}' (priority={}, bundle={}): -{} RON -> runningTotal={}",
                    promotion.getType(), promotion.getName(), promotion.getPriority(),
                    promotion.isBundlePromotion(), latestDiscount.getDiscountAmount(),
                    candidateBreakdown.getFinalTotal());
            return new PromotionAttempt(candidateChain, candidateBreakdown, true);
        }

        log.info("Promotion '{}' (type={}, priority={}) produced 0.00 discount for current cart state; not applied",
                promotion.getName(), promotion.getType(), promotion.getPriority());
        return new PromotionAttempt(currentChain, currentBreakdown, false);
    }

    private record PromotionAttempt(CartPricing chain, PricingBreakdown breakdown, boolean applied) {
    }
}
