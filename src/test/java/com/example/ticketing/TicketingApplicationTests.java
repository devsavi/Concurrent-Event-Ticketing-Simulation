package com.example.ticketing;

import com.example.ticketing.dto.SimulationConfig;
import com.example.ticketing.service.TicketingService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

class TicketingApplicationTests {
    @Test
    void resetReturnsSimulationToIdle() {
        TicketingService service = new TicketingService();
        SimulationConfig config = new SimulationConfig(4, 1, 2, 10, 1, 10, 1, 25.0);

        service.start(config);
        var snapshot = service.stop();
        assertEquals("STOPPED", snapshot.state());
        assertEquals("IDLE", service.reset().state());
    }

    @Test
    void vendorsAndCustomersCompleteWithLimitedPoolCapacity() {
        TicketingService service = new TicketingService();
        SimulationConfig config = new SimulationConfig(1, 2, 8, 10, 2, 10, 4, 25.0);

        assertTimeoutPreemptively(Duration.ofSeconds(3), () -> {
            service.start(config);
            while ("RUNNING".equals(service.snapshot().state())) {
                Thread.sleep(10);
            }

            var snapshot = service.snapshot();
            assertEquals("COMPLETED", snapshot.state());
            assertEquals(8, snapshot.ticketsReleased());
            assertEquals(8, snapshot.ticketsSold());
            assertEquals(0, snapshot.ticketsInPool());

            Map<String, Long> releaseEvents = new HashMap<>();
            for (var event : snapshot.events()) {
                String ticketId = event.message().replaceAll(".*#", "").replaceAll("\\..*", "");
                if ("RELEASE".equals(event.type())) {
                    releaseEvents.put(ticketId, event.id());
                } else if ("PURCHASE".equals(event.type())) {
                    assertTrue(releaseEvents.containsKey(ticketId));
                    assertTrue(releaseEvents.get(ticketId) < event.id());
                }
            }
        });
    }
}
