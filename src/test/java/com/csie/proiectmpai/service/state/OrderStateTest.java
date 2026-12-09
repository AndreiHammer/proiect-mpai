package com.csie.proiectmpai.service.state;

import com.csie.proiectmpai.model.enumtype.OrderAction;
import com.csie.proiectmpai.model.enumtype.OrderStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStateTest {

    private OrderStateResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new OrderStateResolver(List.of(
                new NewOrderState(),
                new PaidOrderState(),
                new ShippedOrderState(),
                new DeliveredOrderState(),
                new CancelledOrderState()
        ));
    }

    @Test
    void newOrderStateAllowsPayAndCancel() {
        assertThat(resolver.getAllowedActions(OrderStatus.NEW))
                .containsExactly(OrderAction.PAY, OrderAction.CANCEL);

        assertThat(resolver.transition(OrderStatus.NEW, OrderAction.PAY)).isEqualTo(OrderStatus.PAID);
        assertThat(resolver.transition(OrderStatus.NEW, OrderAction.CANCEL)).isEqualTo(OrderStatus.CANCELLED);

        assertThatThrownBy(() -> resolver.transition(OrderStatus.NEW, OrderAction.SHIP))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
        assertThatThrownBy(() -> resolver.transition(OrderStatus.NEW, OrderAction.DELIVER))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
    }

    @Test
    void paidOrderStateAllowsShipAndCancel() {
        assertThat(resolver.getAllowedActions(OrderStatus.PAID))
                .containsExactly(OrderAction.SHIP, OrderAction.CANCEL);

        assertThat(resolver.transition(OrderStatus.PAID, OrderAction.SHIP)).isEqualTo(OrderStatus.SHIPPED);
        assertThat(resolver.transition(OrderStatus.PAID, OrderAction.CANCEL)).isEqualTo(OrderStatus.CANCELLED);

        assertThatThrownBy(() -> resolver.transition(OrderStatus.PAID, OrderAction.PAY))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
        assertThatThrownBy(() -> resolver.transition(OrderStatus.PAID, OrderAction.DELIVER))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
    }

    @Test
    void shippedOrderStateAllowsOnlyDeliver() {
        assertThat(resolver.getAllowedActions(OrderStatus.SHIPPED))
                .containsExactly(OrderAction.DELIVER);

        assertThat(resolver.transition(OrderStatus.SHIPPED, OrderAction.DELIVER)).isEqualTo(OrderStatus.DELIVERED);

        assertThatThrownBy(() -> resolver.transition(OrderStatus.SHIPPED, OrderAction.PAY))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
        assertThatThrownBy(() -> resolver.transition(OrderStatus.SHIPPED, OrderAction.SHIP))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
        assertThatThrownBy(() -> resolver.transition(OrderStatus.SHIPPED, OrderAction.CANCEL))
                .isInstanceOf(InvalidOrderStateTransitionException.class);
    }

    @Test
    void deliveredAndCancelledStatesAreTerminal() {
        assertThat(resolver.getAllowedActions(OrderStatus.DELIVERED)).isEmpty();
        assertThat(resolver.getAllowedActions(OrderStatus.CANCELLED)).isEmpty();

        for (OrderAction action : OrderAction.values()) {
            assertThatThrownBy(() -> resolver.transition(OrderStatus.DELIVERED, action))
                    .isInstanceOf(InvalidOrderStateTransitionException.class);
            assertThatThrownBy(() -> resolver.transition(OrderStatus.CANCELLED, action))
                    .isInstanceOf(InvalidOrderStateTransitionException.class);
        }
    }

    @Test
    void resolverRejectsNullStatusOrAction() {
        assertThatThrownBy(() -> resolver.resolve(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> resolver.transition(OrderStatus.NEW, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
