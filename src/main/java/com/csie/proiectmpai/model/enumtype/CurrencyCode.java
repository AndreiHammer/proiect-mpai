package com.csie.proiectmpai.model.enumtype;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CurrencyCode {
    RON("RON"),
    EUR("EUR");

    private final String currencyCode;
}
