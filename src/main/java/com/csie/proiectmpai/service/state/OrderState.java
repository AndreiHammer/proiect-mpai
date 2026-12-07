package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;

import java.util.List;

public interface OrderState {

    OrderStatus getStatus();

    List<OrderAction> allowedActions();

    default OrderStatus pay() {
        throw new InvalidOrderStateTransitionException(getStatus(), OrderAction.PAY);
    }

    default OrderStatus ship() {
        throw new InvalidOrderStateTransitionException(getStatus(), OrderAction.SHIP);
    }

    default OrderStatus deliver() {
        throw new InvalidOrderStateTransitionException(getStatus(), OrderAction.DELIVER);
    }

    default OrderStatus cancel() {
        throw new InvalidOrderStateTransitionException(getStatus(), OrderAction.CANCEL);
    }

    default OrderStatus apply(OrderAction action) {
        return switch (action) {
            case PAY -> pay();
            case SHIP -> ship();
            case DELIVER -> deliver();
            case CANCEL -> cancel();
        };
    }
}
