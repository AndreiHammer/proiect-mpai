package com.csie.proiectmpai.model.enumtype;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ProductCategory {
    BOOKS("BOOKS"),
    ELECTRONICS("ELECTRONICS"),
    HOME("HOME"),
    ACCESSORIES("ACCESSORIES");

    private final String category;
}
