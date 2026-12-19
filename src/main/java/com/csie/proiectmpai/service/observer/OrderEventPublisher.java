package com.csie.proiectmpai.service.observer;

import com.csie.proiectmpai.model.dto.OrderEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
@Slf4j
public class OrderEventPublisher {
    private final CopyOnWriteArrayList<OrderObserver> observers;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Autowired
    public OrderEventPublisher(List<OrderObserver> observers,
                               ApplicationEventPublisher applicationEventPublisher) {
        this.observers = new CopyOnWriteArrayList<>(observers);
        this.applicationEventPublisher = applicationEventPublisher;
    }

    // Keeps pure unit tests (new OrderEventPublisher(List.of(...))) working without Spring
    OrderEventPublisher(List<OrderObserver> observers) {
        this(observers, null);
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

        if (applicationEventPublisher != null) {
            applicationEventPublisher.publishEvent(event);
        } else {
            notifyObservers(event);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOrderEventCommitted(OrderEvent event) {
        notifyObservers(event);
    }

    private void notifyObservers(OrderEvent event) {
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