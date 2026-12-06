package com.csie.proiectmpai.model.enumtype;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PromotionType {
    PERCENTAGE("Percentage Discount"),
    BUY_TWO_GET_ONE("2+1 Free"),
    THRESHOLD("Order Threshold");

    private final String displayName;
}
