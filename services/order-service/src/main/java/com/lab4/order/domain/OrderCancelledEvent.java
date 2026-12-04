package com.lab4.order.domain;

public record OrderCancelledEvent(String orderId, String reason) {}