package com.lab4.order.api;

import com.lab4.order.domain.*;
import com.lab4.order.saga.OrderSaga;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/appointments")
@CrossOrigin(origins = "*")
public class OrderController {

    private final OrderRepository repo;
    private final OrderSaga saga;

    public OrderController(OrderRepository repo, OrderSaga saga) {
        this.repo = repo;
        this.saga = saga;
    }

    @PostMapping
    public ResponseEntity<Order> create(@RequestBody CreateOrderRequest req) {
        if (req.items() == null || req.items().isEmpty())
            throw new IllegalArgumentException("items must not be empty");

        Order o = new Order();
        o.setId(UUID.randomUUID().toString());
        o.setCustomerId(req.customerId());
        o.setItems(req.items());
        BigDecimal total = req.items().stream()
                .map(i -> i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        o.setTotal(total);
        o.setStatus(OrderStatus.PENDING_PAYMENT);
        o.setCreatedAt(Instant.now());
        repo.save(o);

        saga.startAsync(o);
        return ResponseEntity.accepted().body(o);
    }

    @GetMapping("/{id}")
    public Order get(@PathVariable String id) {
        return repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("order not found: " + id));
    }
}