package com.lab4.notification.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String orderId;
    private String message;
    private Instant createdAt = Instant.now();

    public Notification() {}

    public Notification(String orderId, String message) {
        this.orderId = orderId;
        this.message = message;
    }

    public Long getId() { return id; }
    public String getOrderId() { return orderId; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}