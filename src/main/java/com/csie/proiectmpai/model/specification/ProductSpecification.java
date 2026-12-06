package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.model.entity.Product;
import com.csie.proiectmpai.model.enumtype.ProductCategory;
import com.csie.proiectmpai.utils.Constants;
import jakarta.persistence.criteria.Predicate;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@NoArgsConstructor
public class ProductSpecification {

    public static Specification<Product> hasCategory(ProductCategory category) {
        return (root, query, criteriaBuilder) ->
                category == null ? criteriaBuilder.conjunction() : criteriaBuilder.equal(root.get(Constants.PRODUCT_FIELD_CATEGORY), category);
    }

    public static Specification<Product> hasPriceBetween(BigDecimal minPrice, BigDecimal maxPrice) {
        return (root, query, criteriaBuilder) -> {
            final List<Predicate> predicates = new ArrayList<>();
            if (minPrice != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get(Constants.PRODUCT_FIELD_PRICE), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get(Constants.PRODUCT_FIELD_PRICE), maxPrice));
            }
            return criteriaBuilder.and(predicates.toArray((Predicate[]::new)));
        };
    }

    public static Specification<Product> containsKeyword(String keyword) {
        return (root, query, criteriaBuilder) -> {
            if (keyword == null || keyword.isBlank()) {
                return criteriaBuilder.conjunction();
            }
            final String pattern = "%" + keyword.trim().toLowerCase() + "%";
            return criteriaBuilder.or(
                    criteriaBuilder.like(criteriaBuilder.lower(root.get(Constants.PRODUCT_FIELD_NAME)), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(root.get(Constants.PRODUCT_FIELD_DESCRIPTION)), pattern),
                    criteriaBuilder.like(criteriaBuilder.lower(root.get(Constants.PRODUCT_FIELD_SKU)), pattern)
            );
        };
    }

    public static Specification<Product> isInStock() {
        return (root, query, criteriaBuilder) -> criteriaBuilder.greaterThan(root.get(Constants.PRODUCT_FIELD_STOCK_QUANTITY), 0);
    }
}
