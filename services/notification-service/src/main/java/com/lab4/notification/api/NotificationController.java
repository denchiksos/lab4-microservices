package com.lab4.notification.api;

import com.lab4.notification.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository repo;

    public NotificationController(NotificationRepository repo) {
        this.repo = repo;
    }

    public record CreateNotificationRequest(String orderId, String message) {}

    @PostMapping
    public ResponseEntity<Notification> create(@RequestBody CreateNotificationRequest req) {
        if (req.orderId() == null || req.message() == null)
            throw new IllegalArgumentException("orderId and message required");
        Notification n = repo.save(new Notification(req.orderId(), req.message()));
        return ResponseEntity.ok(n);
    }

    @GetMapping("/{orderId}")
    public List<Notification> byOrder(@PathVariable String orderId) {
        return repo.findByOrderId(orderId);
    }
}