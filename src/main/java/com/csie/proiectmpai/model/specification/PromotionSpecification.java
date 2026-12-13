package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.model.entity.Promotion;
import com.csie.proiectmpai.model.enumtype.CurrencyCode;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.model.valueobject.Money;
import com.csie.proiectmpai.utils.Constants;
import jakarta.persistence.criteria.Path;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Set;

@NoArgsConstructor
public class PromotionSpecification {

    public static Specification<Promotion> isActive() {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.isTrue(root.get(Constants.PROMOTION_FIELD_ACTIVE));
    }

    public static Specification<Promotion> appliesToCategories(Set<ProductCategory> categories) {
        return (root, query, criteriaBuilder) -> {
            var targetCategory = root.get(Constants.PROMOTION_FIELD_TARGET_CATEGORY);
            var cartWidePromotion = criteriaBuilder.isNull(targetCategory);

            if (categories == null || categories.isEmpty()) {
                return cartWidePromotion;
            }

            return criteriaBuilder.or(cartWidePromotion, targetCategory.in(categories));
        };
    }

    public static Specification<Promotion> eligibleForSubtotal(Money subtotal) {
        return (root, query, criteriaBuilder) -> {
            final var minOrderPath = root.get(Constants.PROMOTION_FIELD_MIN_ORDER_AMOUNT);
            final Path<BigDecimal> minOrderAmount = minOrderPath.get(Constants.MONEY_FIELD_AMOUNT);
            final Path<CurrencyCode> minOrderCurrency = minOrderPath.get(Constants.MONEY_FIELD_CURRENCY_CODE);
            final var noMinimum = criteriaBuilder.isNull(minOrderAmount);

            if (subtotal == null) {
                return noMinimum;
            }

            final var meetsMinimum = criteriaBuilder.and(
                    criteriaBuilder.equal(minOrderCurrency, subtotal.getCurrencyCode()),
                    criteriaBuilder.lessThanOrEqualTo(minOrderAmount, subtotal.getAmount())
            );

            return criteriaBuilder.or(noMinimum, meetsMinimum);
        };
    }
}
