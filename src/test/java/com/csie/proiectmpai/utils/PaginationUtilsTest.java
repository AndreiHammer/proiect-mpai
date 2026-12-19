package com.csie.proiectmpai.utils;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

class PaginationUtilsTest {

    @Test
    void unsortedNormalizesNullUnpagedClampsSizeAndStripsSort() {
        Pageable fromNull = PaginationUtils.unsorted(null);
        assertThat(fromNull.getPageNumber()).isZero();
        assertThat(fromNull.getPageSize()).isEqualTo(PaginationUtils.DEFAULT_PAGE_SIZE);
        assertThat(fromNull.getSort().isUnsorted()).isTrue();

        Pageable fromUnpaged = PaginationUtils.unsorted(Pageable.unpaged());
        assertThat(fromUnpaged.getPageNumber()).isZero();
        assertThat(fromUnpaged.getPageSize()).isEqualTo(PaginationUtils.DEFAULT_PAGE_SIZE);
        assertThat(fromUnpaged.getSort().isUnsorted()).isTrue();

        Pageable sortedAndOversized = PageRequest.of(2, 500, Sort.by(Sort.Direction.DESC, "id"));
        Pageable clamped = PaginationUtils.unsorted(sortedAndOversized);
        assertThat(clamped.getPageNumber()).isEqualTo(2);
        assertThat(clamped.getPageSize()).isEqualTo(PaginationUtils.MAX_PAGE_SIZE);
        assertThat(clamped.getSort().isUnsorted()).isTrue();
    }

    @Test
    void withSortAppliesProvidedSortAndHandlesNullOrUnsorted() {
        Sort byNameAsc = Sort.by(Sort.Direction.ASC, "name");

        Pageable fromNull = PaginationUtils.withSort(null, byNameAsc);
        assertThat(fromNull.getPageNumber()).isZero();
        assertThat(fromNull.getPageSize()).isEqualTo(PaginationUtils.DEFAULT_PAGE_SIZE);
        assertThat(fromNull.getSort()).isEqualTo(byNameAsc);

        Pageable incomingSorted = PageRequest.of(1, 15, Sort.by(Sort.Direction.DESC, "id"));
        Pageable replacedSort = PaginationUtils.withSort(incomingSorted, byNameAsc);
        assertThat(replacedSort.getPageNumber()).isEqualTo(1);
        assertThat(replacedSort.getPageSize()).isEqualTo(15);
        assertThat(replacedSort.getSort()).isEqualTo(byNameAsc);

        Pageable withNullSort = PaginationUtils.withSort(incomingSorted, null);
        assertThat(withNullSort.getSort().isUnsorted()).isTrue();

        Pageable withUnsorted = PaginationUtils.withSort(incomingSorted, Sort.unsorted());
        assertThat(withUnsorted.getSort().isUnsorted()).isTrue();
    }

    @Test
    void dropdownLimitReturnsBoundedFirstPage() {
        Pageable dropdown = PaginationUtils.dropdownLimit();
        assertThat(dropdown.getPageNumber()).isZero();
        assertThat(dropdown.getPageSize()).isEqualTo(PaginationUtils.DROPDOWN_PAGE_SIZE);
        assertThat(dropdown.getSort().isUnsorted()).isTrue();
    }
}
