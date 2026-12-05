package com.csie.proiectmpai.model.specification;

import com.csie.proiectmpai.model.entity.Product;
import lombok.RequiredArgsConstructor;

import java.util.Locale;

@RequiredArgsConstructor
public class ProductKeywordSpecification implements Specification_DP<Product> {
    private final String keyword;

    @Override
    public boolean isSatisfiedBy(Product candidate) {
        if (candidate == null) {
            return false;
        }
        if (keyword == null || keyword.isBlank()) {
            return true;
        }

        final String normalizedKeyword = keyword.trim().toLowerCase(Locale.ROOT);
        return containsKeyword(candidate.getName(), normalizedKeyword)
                || containsKeyword(candidate.getDescription(), normalizedKeyword)
                || containsKeyword(candidate.getSku(), normalizedKeyword);
    }

    private boolean containsKeyword(String field, String normalizedKeyword) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(normalizedKeyword);
    }
}
