package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ProductCategorySpecification implements Specification_DP<Product> {

    private final ProductCategory productCategory;

    @Override
    public boolean isSatisfiedBy(Product candidate) {
        if (productCategory == null) {
            return true;
        }
        return candidate != null && productCategory == candidate.getCategory();
    }

}
