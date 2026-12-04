package com.lab4.payment.api;

import com.lab4.payment.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentRepository repo;
    private final RestTemplate http = new RestTemplate();
    private final String pspUrl = "http://localhost:8090";

    public PaymentController(PaymentRepository repo) {
        this.repo = repo;
    }

    public record PayRequest(String orderId, BigDecimal amount) {}

    @PostMapping
    public ResponseEntity<Payment> pay(@RequestBody PayRequest req) {
        if (req.amount() == null || req.amount().signum() <= 0)
            throw new IllegalArgumentException("amount must be > 0");

        Payment p = new Payment();
        p.setId(UUID.randomUUID().toString());
        p.setOrderId(req.orderId());
        p.setAmount(req.amount());
        p.setStatus(PaymentStatus.PENDING);
        repo.save(p);

        try {
            var resp = http.postForEntity(
                    pspUrl + "/psp/charge",
                    Map.of("orderId", req.orderId(), "amount", req.amount()),
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful()) {
                p.setStatus(PaymentStatus.SUCCESS);
            } else {
                p.setStatus(PaymentStatus.FAILED);
            }
        } catch (Exception e) {
            p.setStatus(PaymentStatus.FAILED);
        }
        repo.save(p);

        if (p.getStatus() == PaymentStatus.FAILED)
            throw new IllegalStateException("payment declined");

        return ResponseEntity.ok(p);
    }

    @GetMapping("/{id}")
    public Payment get(@PathVariable String id) {
        return repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("payment not found"));
    }
}