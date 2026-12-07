package com.csie.proiectmpai.model.enumtype;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum OrderAction {
    PAY("Mark as Paid"),
    SHIP("Ship Order"),
    DELIVER("Mark as Delivered"),
    CANCEL("Cancel Order");

    private final String displayName;
}