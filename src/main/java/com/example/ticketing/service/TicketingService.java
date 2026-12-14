package com.example.ticketing.service;

import com.example.ticketing.dto.SimulationConfig;
import com.example.ticketing.dto.SimulationEvent;
import com.example.ticketing.dto.SimulationSnapshot;
import com.example.ticketing.model.Ticket;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class TicketingService {
    private static final int MAX_EVENTS = 100;
    private static final long QUEUE_WAIT_MILLIS = 100;

    private final Queue<SimulationEvent> events = new ArrayDeque<>();
    private final AtomicInteger nextTicketId = new AtomicInteger();
    private final AtomicInteger ticketsReleased = new AtomicInteger();
    private final AtomicInteger ticketsSold = new AtomicInteger();
    private final AtomicInteger vendorsRemaining = new AtomicInteger();
    private volatile String state = "IDLE";
    private volatile SimulationConfig config;
    private volatile ArrayBlockingQueue<Ticket> ticketPool;
    private volatile ExecutorService workers;
    private volatile int activeVendors;
    private volatile int activeCustomers;
    private long nextEventId;
    private volatile int runId;

    public synchronized SimulationSnapshot start(SimulationConfig simulationConfig) {
        if ("RUNNING".equals(state)) {
            throw new IllegalStateException("A simulation is already running.");
        }

        stopWorkers();
        int currentRun = ++runId;
        config = simulationConfig;
        ticketPool = new ArrayBlockingQueue<>(simulationConfig.maxTicketCapacity());
        nextTicketId.set(0);
        ticketsReleased.set(0);
        ticketsSold.set(0);
        vendorsRemaining.set(simulationConfig.noOfVendors());
        activeVendors = simulationConfig.noOfVendors();
        activeCustomers = simulationConfig.noOfCustomers();
        clearEvents();
        state = "RUNNING";
        addEvent("SYSTEM", "Simulation started with " + simulationConfig.totalTickets() + " tickets.");

        workers = Executors.newFixedThreadPool(
                simulationConfig.noOfVendors() + simulationConfig.noOfCustomers());
        for (int i = 1; i <= simulationConfig.noOfVendors(); i++) {
            int vendorId = i;
            workers.submit(() -> runVendor(currentRun, vendorId));
        }
        for (int i = 1; i <= simulationConfig.noOfCustomers(); i++) {
            int customerId = i;
            workers.submit(() -> runCustomer(currentRun, customerId));
        }
        return snapshot();
    }

    public synchronized SimulationSnapshot restart() {
        if (config == null) {
            throw new IllegalStateException("Configure the simulation before starting it.");
        }
        return start(config);
    }

    public synchronized SimulationSnapshot stop() {
        if ("RUNNING".equals(state)) {
            state = "STOPPED";
            addEvent("SYSTEM", "Simulation stopped.");
            stopWorkers();
        }
        return snapshot();
    }

    public synchronized SimulationSnapshot reset() {
        if ("RUNNING".equals(state)) {
            throw new IllegalStateException("Stop the simulation before resetting it.");
        }
        stopWorkers();
        runId++;
        config = null;
        ticketPool = null;
        state = "IDLE";
        activeVendors = 0;
        activeCustomers = 0;
        nextTicketId.set(0);
        ticketsReleased.set(0);
        ticketsSold.set(0);
        vendorsRemaining.set(0);
        clearEvents();
        return snapshot();
    }

    public SimulationSnapshot snapshot() {
        ArrayBlockingQueue<Ticket> pool = ticketPool;
        int available = pool == null ? 0 : pool.size();
        int remaining = config == null ? 0 : Math.max(0, config.totalTickets() - ticketsReleased.get());
        List<SimulationEvent> recentEvents;
        synchronized (events) {
            recentEvents = List.copyOf(events);
        }
        return new SimulationSnapshot(
                state, config, ticketsReleased.get(), ticketsSold.get(), available, remaining,
                activeVendors, activeCustomers, recentEvents);
    }

    private void runVendor(int currentRun, int vendorId) {
        SimulationConfig currentConfig = config;
        ArrayBlockingQueue<Ticket> currentPool = ticketPool;
        try {
            while (currentRun == runId && "RUNNING".equals(state) && !Thread.currentThread().isInterrupted()) {
                int ticketId = nextTicketId.getAndIncrement();
                if (ticketId >= currentConfig.totalTickets()) {
                    return;
                }
                Ticket ticket = new Ticket(ticketId + 1L, "Standard", currentConfig.ticketPrice(), Instant.now());
                boolean released = false;
                while (currentRun == runId && "RUNNING".equals(state)
                        && !Thread.currentThread().isInterrupted() && !released) {
                    synchronized (this) {
                        if (currentRun != runId || !"RUNNING".equals(state)) {
                            return;
                        }
                        released = currentPool.offer(ticket);
                        if (released) {
                            ticketsReleased.incrementAndGet();
                            addEvent("RELEASE", "Vendor " + vendorId + " released ticket #" + ticket.id() + ".");
                        }
                    }
                    if (!released) {
                        Thread.sleep(QUEUE_WAIT_MILLIS);
                    }
                }
                if (!released) {
                    return;
                }
                if (ticketsReleased.get() < currentConfig.totalTickets()) {
                    Thread.sleep(currentConfig.ticketReleaseRate());
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            synchronized (this) {
                if (currentRun == runId) {
                    vendorsRemaining.decrementAndGet();
                    activeVendors = Math.max(0, activeVendors - 1);
                    completeIfFinished(currentRun);
                }
            }
        }
    }

    private void runCustomer(int currentRun, int customerId) {
        SimulationConfig currentConfig = config;
        ArrayBlockingQueue<Ticket> currentPool = ticketPool;
        int purchased = 0;
        try {
            while (currentRun == runId && "RUNNING".equals(state) && !Thread.currentThread().isInterrupted()
                    && purchased < currentConfig.ticketAmount()) {
                Ticket ticket;
                synchronized (this) {
                    if (currentRun != runId || !"RUNNING".equals(state)) {
                        return;
                    }
                    ticket = currentPool.poll();
                    if (ticket != null) {
                        purchased++;
                        ticketsSold.incrementAndGet();
                        addEvent("PURCHASE", "Customer " + customerId + " purchased ticket #" + ticket.id() + ".");
                    }
                }
                if (ticket == null && vendorsRemaining.get() == 0) {
                    return;
                }
                if (ticket == null && purchased < currentConfig.ticketAmount()) {
                    Thread.sleep(QUEUE_WAIT_MILLIS);
                } else if (purchased < currentConfig.ticketAmount()) {
                    Thread.sleep(currentConfig.ticketRetrievalRate());
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            synchronized (this) {
                if (currentRun == runId) {
                    activeCustomers = Math.max(0, activeCustomers - 1);
                    completeIfFinished(currentRun);
                }
            }
        }
    }

    private synchronized void completeIfFinished(int currentRun) {
        if (currentRun == runId && activeVendors == 0 && activeCustomers == 0 && "RUNNING".equals(state)) {
            state = "COMPLETED";
            addEvent("SYSTEM", "All vendors and customers have finished.");
            stopWorkers();
        }
    }

    private void addEvent(String type, String message) {
        synchronized (events) {
            if (events.size() == MAX_EVENTS) {
                events.remove();
            }
            events.add(new SimulationEvent(++nextEventId, Instant.now(), type, message));
        }
    }

    private void clearEvents() {
        synchronized (events) {
            events.clear();
            nextEventId = 0;
        }
    }

    private synchronized void stopWorkers() {
        ExecutorService currentWorkers = workers;
        workers = null;
        if (currentWorkers != null) {
            currentWorkers.shutdownNow();
        }
    }
}
