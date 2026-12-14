# Ticketflow - Concurrent Event Ticketing Simulation

Ticketflow is a full-stack demonstration of the **producer-consumer concurrency pattern**. Multiple vendors release event tickets into a shared, capacity-limited pool while customers purchase tickets concurrently. The live dashboard visualizes the inventory, worker activity, sales progress, and recent events.

## Interface preview

### Ready to run

The initial dashboard lets you configure the ticket inventory, pool capacity, vendors, customers, and activity intervals before starting.

![Ticketflow dashboard ready to run](./image1.png)

### Simulation complete

While the simulation runs, the dashboard updates ticket totals, sales value, pool occupancy, worker counts, progress, and the event feed. This screenshot shows a completed run.

![Ticketflow dashboard after simulation completes](./image2.png)

## Features

- Concurrent vendor and customer workers
- Bounded, thread-safe ticket pool
- Configurable ticket count, capacity, price, number of vendors/customers, and activity intervals
- Live counters, pool occupancy visualization, sales progress, and recent event feed
- Start, stop, restart, and reset controls
- Input validation and clear API errors

## Technology

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 3.4, Spring Web, Bean Validation |
| Frontend | React 18, Vite 6, Lucide icons |
| Concurrency | Java executor workers and a bounded blocking ticket queue |

## Run locally

### Prerequisites

- Java 21
- Maven 3.9+
- Node.js 20+

### 1. Start the backend

From the repository root, open a terminal and run:

```powershell
mvn spring-boot:run
```

The API starts at `http://localhost:8081`.

### 2. Start the frontend

Open a second terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open **http://localhost:5173** in your browser. The Vite development server proxies `/api` requests to the backend on port `8081`.

Stop either development server with `Ctrl+C` in its terminal.

## API

Base URL: `http://localhost:8081/api/ticketing`

| Method | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/api/ticketing` | Get current state, configuration, counters, and up to 100 recent events |
| `POST` | `/api/ticketing/start` | Start a simulation with the supplied JSON configuration |
| `POST` | `/api/ticketing/start-ticketing` | Restart the most recently configured simulation |
| `POST` | `/api/ticketing/stop-ticketing` | Stop active workers |
| `POST` | `/api/ticketing/reset` | Clear the simulation after it has stopped or completed |

### Start request

Send this JSON body to `POST /api/ticketing/start`:

```json
{
  "maxTicketCapacity": 10,
  "noOfVendors": 3,
  "totalTickets": 100,
  "ticketReleaseRate": 350,
  "noOfCustomers": 8,
  "ticketRetrievalRate": 700,
  "ticketAmount": 12,
  "ticketPrice": 45
}
```

`ticketReleaseRate` and `ticketRetrievalRate` are in milliseconds. The API validates configuration limits and returns `400 Bad Request` for invalid input or `409 Conflict` for incompatible lifecycle actions.

## Project structure

```text
.
|-- frontend/                 # React dashboard and Vite configuration
|-- src/main/java/            # Spring Boot API, simulation, and ticket model
|-- src/main/resources/       # Application configuration
|-- src/test/java/            # Backend tests
|-- image1.png                # Ready-state UI screenshot
|-- image2.png                # Completed-simulation UI screenshot
`-- pom.xml                   # Maven backend build
```

## Verify

Run backend tests from the repository root:

```powershell
mvn test
```

Build the frontend:

```powershell
cd frontend
npm run build
```

## Deployment note

The frontend can be deployed as a Vite application. The Spring Boot simulation uses background threads and in-memory state, so deploy it as a persistent Java service rather than a short-lived serverless function. For a production frontend/backend split, configure the frontend to call the deployed backend URL and configure backend CORS for the frontend's domain. The current Vite proxy is for local development.
