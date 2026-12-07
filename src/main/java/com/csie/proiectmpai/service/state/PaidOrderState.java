package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PaidOrderState implements OrderState {

    @Override
    public OrderStatus getStatus() {
        return OrderStatus.PAID;
    }

    @Override
    public List<OrderAction> allowedActions() {
        return List.of(OrderAction.SHIP, OrderAction.CANCEL);
    }

    @Override
    public OrderStatus ship() {
        return OrderStatus.SHIPPED;
    }

    @Override
    public OrderStatus cancel() {
        return OrderStatus.CANCELLED;
    }
}
