package com.example.ticketing.controller;

import com.example.ticketing.dto.SimulationConfig;
import com.example.ticketing.dto.SimulationSnapshot;
import com.example.ticketing.service.TicketingService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ticketing")
public class TicketingController {
    private final TicketingService ticketingService;

    public TicketingController(TicketingService ticketingService) {
        this.ticketingService = ticketingService;
    }

    @GetMapping
    public SimulationSnapshot getStatus() {
        return ticketingService.snapshot();
    }

    @PostMapping("/start")
    public SimulationSnapshot start(@Valid @RequestBody SimulationConfig config) {
        return ticketingService.start(config);
    }

    @PostMapping("/start-ticketing")
    public SimulationSnapshot restart() {
        return ticketingService.restart();
    }

    @PostMapping("/stop-ticketing")
    public SimulationSnapshot stop() {
        return ticketingService.stop();
    }

    @PostMapping("/reset")
    public SimulationSnapshot reset() {
        return ticketingService.reset();
    }
}
