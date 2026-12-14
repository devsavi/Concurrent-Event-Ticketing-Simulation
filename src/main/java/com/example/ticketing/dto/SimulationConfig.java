package com.example.ticketing.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SimulationConfig(
        @Min(1) @Max(500) int maxTicketCapacity,
        @Min(1) @Max(20) int noOfVendors,
        @Min(1) @Max(10000) int totalTickets,
        @Min(10) @Max(60000) int ticketReleaseRate,
        @Min(1) @Max(50) int noOfCustomers,
        @Min(10) @Max(60000) int ticketRetrievalRate,
        @Min(1) @Max(10000) int ticketAmount,
        @DecimalMin("0.01") double ticketPrice
) {
}
