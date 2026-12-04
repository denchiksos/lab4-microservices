package com.lab4.order.saga;

import com.lab4.order.domain.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class OrderSaga {

    private final OrderRepository repo;
    private RestTemplate http;
    private final ApplicationEventPublisher events;

    public OrderSaga(OrderRepository repo, ApplicationEventPublisher events) {
        this.repo = repo;
        this.events = events;
        this.http = new RestTemplate();
    }

    // Геттер и сеттер нужны для теста
    public RestTemplate getHttp() {
        return http;
    }

    public void setHttp(RestTemplate http) {
        this.http = http;
    }

    @Async
    public void startAsync(Order order) {
        try {
            // Шаг 1: резерв на складе
            var reserveResp = http.postForEntity(
                    "http://localhost:8083/api/schedule/book",
                    Map.of("orderId", order.getId(), "items", order.getItems()),
                    Map.class);
            if (!reserveResp.getStatusCode().is2xxSuccessful())
                throw new IllegalStateException("inventory reserve failed");

            // Шаг 2: оплата
            var payResp = http.postForEntity(
                    "http://localhost:8082/api/payments",
                    Map.of("orderId", order.getId(), "amount", order.getTotal()),
                    Map.class);
            if (!payResp.getStatusCode().is2xxSuccessful())
                throw new IllegalStateException("payment failed");

            order.setStatus(OrderStatus.PAID);
            repo.save(order);
            events.publishEvent(new OrderPaidEvent(order.getId(), order.getCustomerId()));

            // Асинхронное уведомление через HTTP (in-memory broker мок)
            try {
                http.postForEntity(
                        "http://localhost:8084/api/notifications",
                        Map.of("orderId", order.getId(),
                               "message", "Заказ " + order.getId() + " оплачен. Спасибо!"),
                        Map.class);
            } catch (Exception ignored) { }

        } catch (Exception e) {
            compensate(order, e.getMessage());
        }
    }

    private void compensate(Order order, String reason) {
        try {
            http.postForEntity(
                    "http://localhost:8083/api/schedule/cancel",
                    Map.of("orderId", order.getId()),
                    Void.class);
        } catch (Exception ignored) { }

        order.setStatus(OrderStatus.CANCELLED);
        repo.save(order);
        events.publishEvent(new OrderCancelledEvent(order.getId(), reason));

        try {
            http.postForEntity(
                    "http://localhost:8084/api/notifications",
                    Map.of("orderId", order.getId(),
                           "message", "Заказ " + order.getId() + " отменён: " + reason),
                    Map.class);
        } catch (Exception ignored) { }
    }
}