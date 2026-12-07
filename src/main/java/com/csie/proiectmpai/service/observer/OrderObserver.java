package com.csie.proiectmpai.service.observer;

import com.csie.proiectmpai.model.dto.OrderEvent;

public interface OrderObserver {
    void onOrderEvent(OrderEvent order);
}
