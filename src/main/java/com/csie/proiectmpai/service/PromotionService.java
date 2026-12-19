package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.PricingBreakdown;
import com.csie.proiectmpai.model.dto.PricingContext;
import com.csie.proiectmpai.model.dto.PricingLineItem;
import com.csie.proiectmpai.model.dto.PromotionDto;
import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.enumtype.PromotionType;
import com.csie.proiectmpai.model.form.PromotionForm;
import com.csie.proiectmpai.model.specification.PromotionSpecification;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.repository.PromotionRepository;
import com.csie.proiectmpai.service.promotion.BaseCartPricing;
import com.csie.proiectmpai.service.promotion.CartPricing;
import com.csie.proiectmpai.service.promotion.factory.PromotionFactoryProvider;
import com.csie.proiectmpai.utils.Constants;
import com.csie.proiectmpai.utils.PaginationUtils;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

import static com.csie.proiectmpai.utils.ShopUtils.scaleMoney;
import static com.csie.proiectmpai.utils.ShopUtils.toRonOrNull;
import static com.csie.proiectmpai.utils.ShopUtils.trimOrNull;

@Service
@Slf4j
@RequiredArgsConstructor
public class PromotionService {
    private final PromotionRepository promotionRepository;
    private final PromotionFactoryProvider promotionFactoryProvider;
    private final MpaiShopMapper mpaiShopMapper;

    @Transactional(readOnly = true)
    public List<PromotionDto> getActivePromotions() {
        return toPromotionDtos(getActivePromotionEntities());
    }

    @Transactional(readOnly = true)
    public Page<PromotionDto> getActivePromotions(Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<PromotionDto> activePromotions = promotionRepository
                .findByActiveTrueOrderByPriorityAscIdAsc(normalized)
                .map(mpaiShopMapper::toPromotionDto);

        log.debug("Fetched page {} ({} of {} active promotions)",
                activePromotions.getNumber(), activePromotions.getNumberOfElements(),
                activePromotions.getTotalElements());
        return activePromotions;
    }

    @Transactional(readOnly = true)
    public List<Promotion> getActivePromotionEntities() {
        log.debug("Fetching active promotion entities");
        final List<Promotion> activePromotions = promotionRepository.findByActiveTrueOrderByPriorityAscIdAsc();
        log.debug("Fetched {} active promotion entities from DB", activePromotions.size());
        return activePromotions;
    }

    public List<PromotionDto> toPromotionDtos(List<Promotion> promotions) {
        if (promotions == null || promotions.isEmpty()) {
            return List.of();
        }
        return promotions.stream()
                .map(mpaiShopMapper::toPromotionDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<PromotionDto> getAllPromotions(Pageable pageable) {
        final Pageable normalized = PaginationUtils.unsorted(pageable);
        final Page<PromotionDto> promotions = promotionRepository
                .findAllByOrderByPriorityAsc(normalized)
                .map(mpaiShopMapper::toPromotionDto);

        log.debug("Fetched page {} ({} of {} promotions)",
                promotions.getNumber(), promotions.getNumberOfElements(), promotions.getTotalElements());
        return promotions;
    }

    @Transactional(readOnly = true)
    public PromotionDto getPromotionById(Long promotionId) {
        final Promotion promotion = findPromotionOrThrow(promotionId);
        return mpaiShopMapper.toPromotionDto(promotion);
    }

    @Transactional
    public PromotionDto createPromotion(PromotionForm promotionForm) {
        final Promotion saved = promotionRepository.save(mpaiShopMapper.toPromotion(promotionForm));
        log.info("Created promotion id={} ('{}', type={}, priority={}, active={})",
                saved.getId(), saved.getName(), saved.getType(), saved.getPriority(), saved.isActive());
        return mpaiShopMapper.toPromotionDto(saved);
    }

    @Transactional
    public PromotionDto updatePromotion(Long promotionId, PromotionForm promotionForm) {
        final Promotion promotion = findPromotionOrThrow(promotionId);

        promotion.setName(trimOrNull(promotionForm.getName()));
        promotion.setDescription(trimOrNull(promotionForm.getDescription()));
        promotion.setType(promotionForm.getType());
        promotion.setTargetCategory(promotionForm.getTargetCategory());
        promotion.setDiscountPercentage(promotionForm.getType() == PromotionType.PERCENTAGE
                ? scaleMoney(promotionForm.getDiscountPercentage())
                : null);
        promotion.setDiscountAmount(promotionForm.getType() == PromotionType.THRESHOLD
                ? toRonOrNull(promotionForm.getDiscountAmount())
                : null);
        promotion.setMinOrderAmount(toRonOrNull(promotionForm.getMinOrderAmount()));
        promotion.setPriority(promotionForm.getPriority());
        promotion.setBundlePromotion(promotionForm.isBundlePromotion());
        promotion.setActive(promotionForm.isActive());

        final Promotion updated = promotionRepository.save(promotion);
        log.info("Updated promotion id={} ('{}', type={}, priority={}, active={})",
                updated.getId(), updated.getName(), updated.getType(), updated.getPriority(), updated.isActive());
        return mpaiShopMapper.toPromotionDto(updated);
    }

    @Transactional
    public PromotionDto toggleActive(Long promotionId) {
        final Promotion promotion = findPromotionOrThrow(promotionId);
        promotion.setActive(!promotion.isActive());
        final Promotion updated = promotionRepository.save(promotion);
        log.info("Toggled promotion id={} ('{}') active={}",
                updated.getId(), updated.getName(), updated.isActive());
        return mpaiShopMapper.toPromotionDto(updated);
    }

    @Transactional
    public void deletePromotion(Long promotionId) {
        final Promotion promotion = findPromotionOrThrow(promotionId);
        promotionRepository.delete(promotion);
        log.info("Deleted promotion id={} ('{}')", promotion.getId(), promotion.getName());
    }

    private Promotion findPromotionOrThrow(Long promotionId) {
        log.info("Fetching promotion by id={}", promotionId);
        return promotionRepository.findById(promotionId)
                .orElseThrow(() -> new EntityNotFoundException("Promotion not found with id: " + promotionId));
    }

    @Transactional(readOnly = true)
    public PricingBreakdown calculatePricing(PricingContext context) {
        return calculatePricing(context, this::findEligiblePromotions);
    }

    @Transactional(readOnly = true)
    public PricingBreakdown calculatePricing(PricingContext context, List<Promotion> preloadedActivePromotions) {
        return calculatePricing(context, (categories, subtotal) ->
                filterEligiblePromotions(preloadedActivePromotions, categories, subtotal));
    }

    private PricingBreakdown calculatePricing(
            PricingContext context,
            BiFunction<Set<ProductCategory>, Money, List<Promotion>> eligiblePromotionsResolver) {
        final CartPricing basePricing = new BaseCartPricing();

        if (isEmptyContext(context)) {
            return basePricing.calculate(PricingContext.builder().build());
        }

        final PricingBreakdown initialBreakdown = basePricing.calculate(context);
        final Set<ProductCategory> cartCategories = extractCartCategories(context);
        final List<Promotion> eligiblePromotions = eligiblePromotionsResolver.apply(
                cartCategories, initialBreakdown.getSubtotal());

        final PricingBreakdown finalBreakdown = applyPromotions(
                context, basePricing, initialBreakdown, eligiblePromotions);

        log.debug("Pricing complete: subtotal={}, appliedDiscounts={}, totalDiscount={}, finalTotal={}",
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

    private List<Promotion> findEligiblePromotions(Set<ProductCategory> cartCategories, Money subtotal) {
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

    private List<Promotion> filterEligiblePromotions(
            List<Promotion> preloadedActivePromotions,
            Set<ProductCategory> cartCategories,
            Money subtotal) {
        if (preloadedActivePromotions == null || preloadedActivePromotions.isEmpty()) {
            return List.of();
        }

        return preloadedActivePromotions.stream()
                .filter(promotion -> isPromotionEligible(promotion, cartCategories, subtotal))
                .sorted(Comparator
                        .comparing(Promotion::getPriority, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Promotion::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private boolean isPromotionEligible(
            Promotion promotion,
            Set<ProductCategory> cartCategories,
            Money subtotal) {
        if (promotion == null || !promotion.isActive()) {
            return false;
        }

        final ProductCategory targetCategory = promotion.getTargetCategory();
        if (targetCategory != null && (cartCategories == null || !cartCategories.contains(targetCategory))) {
            return false;
        }

        final Money minOrder = promotion.getMinOrderAmount();
        if (minOrder == null || minOrder.getAmount() == null) {
            return true;
        }

        if (subtotal == null || subtotal.getAmount() == null) {
            return false;
        }

        return Objects.equals(minOrder.getCurrencyCode(), subtotal.getCurrencyCode())
                && minOrder.getAmount().compareTo(subtotal.getAmount()) <= 0;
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
            log.info("Applied {} decorator for promotion '{}' (priority={}, bundle={}): -{} {} -> runningTotal={}",
                    promotion.getType(), promotion.getName(), promotion.getPriority(),
                    promotion.isBundlePromotion(),
                    latestDiscount.getDiscountAmount().getAmount(),
                    latestDiscount.getDiscountAmount().getCurrency(),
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
