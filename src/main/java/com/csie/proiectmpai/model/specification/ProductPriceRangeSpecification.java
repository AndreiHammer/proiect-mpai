package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.model.entity.Product;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;

@RequiredArgsConstructor
public class ProductPriceRangeSpecification implements Specification_DP<Product> {
    private final BigDecimal minPrice;
    private final BigDecimal maxPrice;

    @Override
    public boolean isSatisfiedBy(Product candidate) {
        if (candidate == null) {
            return false;
        }
        final BigDecimal price = candidate.getPrice();
        if (price == null) return false;
        final boolean aboveMinPrice = (minPrice==null) || price.compareTo(minPrice) >= 0;
        final boolean belowMaxPrice = (maxPrice==null) || price.compareTo(maxPrice) <= 0;
        return aboveMinPrice && belowMaxPrice;
    }
}
