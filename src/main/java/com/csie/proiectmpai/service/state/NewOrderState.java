package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class NewOrderState implements OrderState {
    @Override
    public OrderStatus getStatus() {
        return OrderStatus.NEW;
    }

    @Override
    public List<OrderAction> allowedActions() {
        return List.of(OrderAction.PAY, OrderAction.CANCEL);
    }

    @Override
    public OrderStatus pay() {
        return OrderStatus.PAID;
    }

    @Override
    public OrderStatus cancel() {
        return OrderStatus.CANCELLED;
    }
}
