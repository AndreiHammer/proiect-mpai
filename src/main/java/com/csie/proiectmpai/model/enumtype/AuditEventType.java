package com.csie.proiectmpai.model.enumtype;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AuditEventType {
    SYSTEM_INIT("System Initialized"),
    ORDER_CREATED("Order Created"),
    ORDER_STATUS_CHANGED("Order Status Changed"),
    ORDER_CANCELLED("Order Cancelled"),
    LOW_STOCK_ALERT("Low Stock Alert");

    private final String displayName;
}
