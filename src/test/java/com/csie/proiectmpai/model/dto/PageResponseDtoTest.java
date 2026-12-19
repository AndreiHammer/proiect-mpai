package com.csie.proiectmpai.model.dto;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseDtoTest {

    @Test
    void fromMapsFirstMiddleAndLastPagesAccurately() {
        Page<String> firstPage = new PageImpl<>(List.of("a", "b"), PageRequest.of(0, 2), 5);
        PageResponseDto<String> firstDto = PageResponseDto.from(firstPage);

        assertThat(firstDto.getContent()).containsExactly("a", "b");
        assertThat(firstDto.getPage()).isZero();
        assertThat(firstDto.getSize()).isEqualTo(2);
        assertThat(firstDto.getTotalElements()).isEqualTo(5L);
        assertThat(firstDto.getTotalPages()).isEqualTo(3);
        assertThat(firstDto.isFirst()).isTrue();
        assertThat(firstDto.isLast()).isFalse();
        assertThat(firstDto.isHasNext()).isTrue();
        assertThat(firstDto.isHasPrevious()).isFalse();

        Page<String> middlePage = new PageImpl<>(List.of("c", "d"), PageRequest.of(1, 2), 5);
        PageResponseDto<String> middleDto = PageResponseDto.from(middlePage);

        assertThat(middleDto.getContent()).containsExactly("c", "d");
        assertThat(middleDto.getPage()).isEqualTo(1);
        assertThat(middleDto.isFirst()).isFalse();
        assertThat(middleDto.isLast()).isFalse();
        assertThat(middleDto.isHasNext()).isTrue();
        assertThat(middleDto.isHasPrevious()).isTrue();

        Page<String> lastPage = new PageImpl<>(List.of("e"), PageRequest.of(2, 2), 5);
        PageResponseDto<String> lastDto = PageResponseDto.from(lastPage);

        assertThat(lastDto.getContent()).containsExactly("e");
        assertThat(lastDto.getPage()).isEqualTo(2);
        assertThat(lastDto.isFirst()).isFalse();
        assertThat(lastDto.isLast()).isTrue();
        assertThat(lastDto.isHasNext()).isFalse();
        assertThat(lastDto.isHasPrevious()).isTrue();
    }

    @Test
    void fromHandlesNullPageSafely() {
        PageResponseDto<String> emptyDto = PageResponseDto.from(null);

        assertThat(emptyDto.getContent()).isEmpty();
        assertThat(emptyDto.getPage()).isZero();
        assertThat(emptyDto.getSize()).isZero();
        assertThat(emptyDto.getTotalElements()).isZero();
        assertThat(emptyDto.getTotalPages()).isZero();
        assertThat(emptyDto.isFirst()).isTrue();
        assertThat(emptyDto.isLast()).isTrue();
        assertThat(emptyDto.isHasNext()).isFalse();
        assertThat(emptyDto.isHasPrevious()).isFalse();
    }
}
