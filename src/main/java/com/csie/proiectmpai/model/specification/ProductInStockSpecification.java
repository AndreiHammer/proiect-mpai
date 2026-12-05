package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.model.entity.Product;

public class ProductInStockSpecification implements Specification_DP<Product> {

    @Override
    public boolean isSatisfiedBy(Product candidate) {
        return candidate != null && candidate.hasStock();
    }
}
