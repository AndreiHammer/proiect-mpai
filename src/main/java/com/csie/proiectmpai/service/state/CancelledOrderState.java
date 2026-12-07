package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CancelledOrderState implements OrderState {
    @Override
    public OrderStatus getStatus() {
        return OrderStatus.CANCELLED;
    }

    @Override
    public List<OrderAction> allowedActions() {
        return List.of();
    }
}
