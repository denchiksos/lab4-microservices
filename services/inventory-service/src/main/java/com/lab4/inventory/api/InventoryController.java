package com.lab4.inventory.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/schedule")
@CrossOrigin(origins = "*")
public class InventoryController {

    private final Map<String, Integer> stock = new ConcurrentHashMap<>(Map.of(
            "SKU-1", 100,
            "SKU-2", 50,
            "SKU-3", 0
    ));

    private final Map<String, List<Item>> reservations = new ConcurrentHashMap<>();

    public record Item(String sku, int quantity) {}
    public record ReserveRequest(String orderId, List<Item> items) {}
    public record ReleaseRequest(String orderId) {}

    @PostMapping("/book")
    public ResponseEntity<?> reserve(@RequestBody ReserveRequest req) {
        if (req.items() == null || req.items().isEmpty())
            throw new IllegalArgumentException("items must not be empty");

        for (Item item : req.items()) {
            int available = stock.getOrDefault(item.sku(), 0);
            if (available < item.quantity())
                throw new IllegalStateException("not enough stock for " + item.sku());
        }

        for (Item item : req.items()) {
            stock.merge(item.sku(), -item.quantity(), Integer::sum);
        }
        reservations.put(req.orderId(), req.items());

        return ResponseEntity.ok(Map.of("reserved", true, "orderId", req.orderId()));
    }

    @PostMapping("/cancel")
    public ResponseEntity<?> release(@RequestBody ReleaseRequest req) {
        List<Item> items = reservations.remove(req.orderId());
        if (items == null)
            return ResponseEntity.ok(Map.of("released", false));

        for (Item item : items) {
            stock.merge(item.sku(), item.quantity(), Integer::sum);
        }
        return ResponseEntity.ok(Map.of("released", true, "orderId", req.orderId()));
    }

    @GetMapping("/doctors")
    public Map<String, Integer> stock() {
        return stock;
    }
}