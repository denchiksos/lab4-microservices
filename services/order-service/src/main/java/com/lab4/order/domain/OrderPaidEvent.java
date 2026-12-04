package com.lab4.order.domain;

public record OrderPaidEvent(String orderId, String customerId) {}