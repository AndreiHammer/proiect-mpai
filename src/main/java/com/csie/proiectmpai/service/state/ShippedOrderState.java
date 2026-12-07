package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ShippedOrderState implements OrderState {

    @Override
    public OrderStatus getStatus() {
        return OrderStatus.SHIPPED;
    }

    @Override
    public List<OrderAction> allowedActions() {
        return List.of(OrderAction.DELIVER);
    }

    @Override
    public OrderStatus deliver() {
        return OrderStatus.DELIVERED;
    }
}
