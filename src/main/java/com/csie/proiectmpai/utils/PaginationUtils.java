package com.csie.proiectmpai.utils;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PaginationUtils {

    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 100;
    public static final int DROPDOWN_PAGE_SIZE = 100;

    private PaginationUtils() {
    }

    public static Pageable unsorted(Pageable pageable) {
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(0, DEFAULT_PAGE_SIZE);
        }
        final int page = Math.max(0, pageable.getPageNumber());
        final int size = Math.clamp(pageable.getPageSize(), 1, MAX_PAGE_SIZE);
        return PageRequest.of(page, size);
    }

    public static Pageable withSort(Pageable pageable, Sort sort) {
        final Pageable normalized = unsorted(pageable);
        if (sort == null || sort.isUnsorted()) {
            return normalized;
        }
        return PageRequest.of(normalized.getPageNumber(), normalized.getPageSize(), sort);
    }

    public static Pageable dropdownLimit() {
        return PageRequest.of(0, DROPDOWN_PAGE_SIZE);
    }
}
