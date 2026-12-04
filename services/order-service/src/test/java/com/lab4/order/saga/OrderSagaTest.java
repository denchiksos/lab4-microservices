package com.lab4.order.saga;

import com.lab4.order.domain.*;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class OrderSagaTest {

    @Test
    void shouldCancelOrderWhenPaymentFails() {
        // given
        OrderRepository repo = Mockito.mock(OrderRepository.class);
        ApplicationEventPublisher events = Mockito.mock(ApplicationEventPublisher.class);
        
        OrderSaga saga = new OrderSaga(repo, events);

        Order order = new Order();
        order.setId("order-123");
        order.setCustomerId("cust-1");
        order.setTotal(BigDecimal.valueOf(20000));
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setItems(List.of(new OrderItem("SKU-2", 100, BigDecimal.valueOf(200))));

        // Перехватываем RestTemplate
        RestTemplate spyHttp = Mockito.spy(saga.getHttp());
        saga.setHttp(spyHttp);

        // Имитируем ответы: склад ОК, оплата 402 (Ошибка)
        doReturn(ResponseEntity.ok().build())
            .when(spyHttp).postForEntity(eq("http://localhost:8083/api/schedule/book"), any(), eq(Map.class));
        
        doReturn(ResponseEntity.status(402).build())
            .when(spyHttp).postForEntity(eq("http://localhost:8082/api/payments"), any(), eq(Map.class));

        // when
        saga.startAsync(order);

        // then
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        
        // Проверяем, что был вызван эндпоинт отмены резерва
        verify(spyHttp).postForEntity(eq("http://localhost:8083/api/schedule/cancel"), any(), eq(Void.class));
        verify(repo, atLeastOnce()).save(order);
    }
}