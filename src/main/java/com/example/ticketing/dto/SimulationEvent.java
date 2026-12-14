package com.example.ticketing.dto;

import java.time.Instant;

public record SimulationEvent(long id, Instant timestamp, String type, String message) {
}
