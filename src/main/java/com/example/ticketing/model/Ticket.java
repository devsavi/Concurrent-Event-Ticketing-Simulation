package com.example.ticketing.model;

import java.time.Instant;

public record Ticket(long id, String type, double price, Instant releasedAt) {
}
