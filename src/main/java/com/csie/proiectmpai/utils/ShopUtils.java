package com.csie.proiectmpai.utils;

import com.csie.proiectmpai.model.dto.MoneyDto;
import com.csie.proiectmpai.model.valueobject.Money;

import java.math.BigDecimal;

public final class ShopUtils {

    private ShopUtils() {}

    public static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }

    public static BigDecimal scaleMoney(BigDecimal value) {
        return value == null ? null : value.setScale(Money.DEFAULT_SCALE, Money.DEFAULT_ROUNDING_MODE);
    }

    public static Money toRonOrNull(BigDecimal value) {
        return value == null ? null : Money.ofRon(value);
    }

    public static BigDecimal extractAmount(MoneyDto moneyDto) {
        return moneyDto == null ? null : moneyDto.getAmount();
    }

}
