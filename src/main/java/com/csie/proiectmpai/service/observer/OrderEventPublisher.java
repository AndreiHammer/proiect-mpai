package com.csie.proiectmpai.service.observer;

import com.csie.proiectmpai.model.dto.OrderEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
@Slf4j
public class OrderEventPublisher {
    private final CopyOnWriteArrayList<OrderObserver> observers;

    public OrderEventPublisher(List<OrderObserver> observers) {
        this.observers = new CopyOnWriteArrayList<>(observers);
    }

    public void register(OrderObserver observer) {
        if (observer != null) {
            observers.addIfAbsent(observer);
        }
    }

    public void unregister(OrderObserver observer) {
        observers.remove(observer);
    }

    public void publish(OrderEvent event) {
        if (event == null) {
            log.warn("Ignoring null order event");
            return;
        }

        log.info("Publishing order event: type={}, order={}, {} -> {}, message={}",
                event.getEventType(),
                event.getOrderNumber(),
                event.getPreviousStatus(),
                event.getNewStatus(),
                event.getMessage());

        for (OrderObserver observer : observers) {
            try {
                observer.onOrderEvent(event);
            } catch (Exception e) {
                log.error("Observer {} failed to handle event {} for order {}",
                        observer.getClass().getSimpleName(),
                        event.getEventType(),
                        event.getOrderNumber(),
                        e);
            }
        }
    }
}