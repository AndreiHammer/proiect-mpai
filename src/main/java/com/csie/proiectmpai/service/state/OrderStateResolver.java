package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class OrderStateResolver {

    private final Map<OrderStatus, OrderState> states;

    public OrderStateResolver(List<OrderState> stateList) {
        this.states = new EnumMap<>(OrderStatus.class);
        for (OrderState state : stateList) {
            this.states.put(state.getStatus(), state);
        }
    }

    public OrderState resolve(OrderStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Order status must not be null");
        }
        final OrderState state = states.get(status);
        if (state == null) {
            throw new IllegalArgumentException("Unsupported order status: " + status);
        }
        return state;
    }

    public List<OrderAction> getAllowedActions(OrderStatus status) {
        return resolve(status).allowedActions();
    }

    public OrderStatus transition(OrderStatus currentStatus, OrderAction action) {
        if (action == null) {
            throw new IllegalArgumentException("Order action must not be null");
        }
        return resolve(currentStatus).apply(action);
    }
}
