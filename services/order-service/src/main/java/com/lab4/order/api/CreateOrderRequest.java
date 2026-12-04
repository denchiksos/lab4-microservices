package com.lab4.order.api;

import com.lab4.order.domain.OrderItem;
import java.util.List;

public record CreateOrderRequest(String customerId, List<OrderItem> items) {}