package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;

public class InvalidOrderStateTransitionException extends RuntimeException {
    public InvalidOrderStateTransitionException(String message) {
        super(message);
    }

  public InvalidOrderStateTransitionException(OrderStatus currentStatus, OrderAction orderAction) {
    super("Cannot perform action " + orderAction + " when order is in status " + currentStatus);
  }
}
