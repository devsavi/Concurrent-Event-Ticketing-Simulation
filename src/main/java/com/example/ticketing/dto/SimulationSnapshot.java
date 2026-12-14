package com.example.ticketing.dto;

import java.util.List;

public record SimulationSnapshot(
        String state,
        SimulationConfig config,
        int ticketsReleased,
        int ticketsSold,
        int ticketsInPool,
        int ticketsRemainingToRelease,
        int activeVendors,
        int activeCustomers,
        List<SimulationEvent> events
) {
}
