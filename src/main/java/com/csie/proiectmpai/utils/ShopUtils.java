package com.csie.proiectmpai.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class ShopUtils {

    private ShopUtils() {}

    public static String trimOrNull(String value) {
        return value == null ? null : value.trim();
    }

    public static BigDecimal scaleMoney(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

}
