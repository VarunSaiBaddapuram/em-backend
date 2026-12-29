# Event Management & Booking Platform

A production-grade, highly concurrent Event Management and Booking REST API and React client application built with **Spring Boot 4**, **Spring Security 6**, **Spring Data JPA**, and **React 18**.

---

## Table of Contents
1. [Project Overview](#1-project-overview)
2. [Technology Stack](#2-technology-stack)
3. [Architecture & Concurrency Strategy](#3-architecture--concurrency-strategy)
4. [Automatic Waitlist Management & FIFO Promotion](#4-automatic-waitlist-management--fifo-promotion)
5. [Prerequisites & Quick Start](#5-prerequisites--quick-start)
6. [Frontend Application Architecture](#6-frontend-application-architecture)
7. [Database Architecture & PostgreSQL Schema](#7-database-architecture--postgresql-schema)
8. [Docker & Containerized Setup](#8-docker--containerized-setup)
9. [OpenAPI Documentation & Client SDK Snippet](#9-openapi-documentation--client-sdk-snippet)
10. [Authentication & Initial Administrator Setup](#10-authentication--initial-administrator-setup)
11. [Complete REST API Catalog](#11-complete-rest-api-catalog)
12. [RFC 7807 Standard Error Responses](#12-rfc-7807-standard-error-responses)
13. [End-to-End Verification Workflow](#13-end-to-end-verification-workflow)
14. [Automated Testing Suite](#14-automated-testing-suite)
15. [Monitoring, Prometheus Metrics & Grafana](#15-monitoring-prometheus-metrics--grafana)
16. [Submission & Interview Guide](#16-submission--interview-guide)

---

## 1. Project Overview

The Event Management Platform is an enterprise application designed for event scheduling, catalog browsing, ticket reservations, and automated queue handling. Key capabilities include:
- **Stateless JWT Security**: Role-based access control (`ROLE_USER`, `ROLE_ADMIN`) with externalized secrets and BCrypt password hashing.
- **Concurrency-Safe Reservations**: Pessimistic database locking (`SELECT ... FOR UPDATE`) preventing overbooking under high-load flash reservation scenarios.
- **Automatic FIFO Waitlisting**: Fully booked events queue subsequent requests; cancellations automatically promote the earliest waiting booking.
- **Transaction-Bound Notifications**: Events dispatched via `@TransactionalEventListener(phase = AFTER_COMMIT)` to ensure messages are sent only after successful database commits.
- **Springdoc OpenAPI 3.0 / Swagger UI**: Interactive API documentation with Bearer JWT support.
- **React Frontend**: Independently built and hosted React application for user registration, event discovery, seat reservation, and admin management.
- **PostgreSQL DDL & Seed Schema**: Complete schema and seed file (`schema.sql` and `docker/init.sql`).

---

## 2. Technology Stack

- **Backend Framework**: Spring Boot 4 / Java 17+ (Java 21 verified)
- **Security**: Spring Security 6 (Stateless JWT, BCrypt, Method Security, CORS enabled)
- **Persistence**: Spring Data JPA, Hibernate ORM, Criteria API Specifications
- **Databases**: H2 In-Memory (default for zero-setup execution) & PostgreSQL 16 (production profile)
- **Token Format**: JJWT 0.12.x (Modern HMAC-SHA256 signing)
- **Validation**: Jakarta Bean Validation & Custom Constraint Validators
- **API Documentation**: Springdoc OpenAPI Starter WebMVC UI 2.8.x
- **Testing**: JUnit 5, AssertJ, Spring Security Test, MockMvc
- **Frontend**: React 18 and Vite, deployed separately from the backend

---

## 3. Architecture & Concurrency Strategy

### The Overbooking Problem
When multiple users attempt to reserve the last available seat simultaneously, naive check-and-decrement logic (`if (availableSeats > 0) availableSeats--`) suffers from race conditions where multiple threads read `availableSeats = 1` concurrently, creating more confirmed reservations than the physical capacity.

### The Solution: Database-Level Pessimistic Locking
We enforce transactional concurrency using JPA pessimistic write locking:
```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT e FROM Event e WHERE e.id = :id")
Optional<Event> findByIdWithPessimisticLock(@Param("id") Long id);
```
1. **Pessimistic Lock Acquisition**: The SQL query issues `SELECT ... FOR UPDATE` against the target event row.
2. **Atomic Execution**: Seat availability evaluation, seat count decrement, and `Booking` persistence execute within the exact same database transaction (`@Transactional`).
3. **Multi-Instance Coordination**: Coordination happens at the database engine level, ensuring thread and instance safety across clustered containers without relying on in-memory synchronization.

---

## 4. Automatic Waitlist Management & FIFO Promotion

- **Waitlist Enrollment**: When `availableSeats == 0`, new booking requests are persisted with status `WAITLISTED`. `availableSeats` remains `0`.
- **Deterministic FIFO Promotion**:
  When a confirmed booking is cancelled:
  1. The event row is locked under the same pessimistic write lock discipline.
  2. The cancelling booking is updated to `CANCELLED`.
  3. The system queries the earliest waiting candidate:
     ```java
     Optional<Booking> findFirstByEventIdAndStatusOrderByBookedAtAscIdAsc(Long eventId, BookingStatus status);
     ```
     - **Primary Ordering**: `bookedAt ASC` (earliest booking timestamp).
     - **Deterministic Tie-Breaker**: `id ASC` (resolves identical millisecond timestamps).
  4. **Direct Seat Transfer**: If a waitlisted booking exists, it is updated to `CONFIRMED`. The released seat is directly transferred without temporarily inflating or deflating `availableSeats`.
  5. If no waitlisted booking exists, `availableSeats` increments by 1.
- **Waitlist Cancellation**: When a user cancels their `WAITLISTED` booking, its status becomes `CANCELLED`. It is cleanly excluded from FIFO promotion without altering seat counts.

---

## 5. Prerequisites & Quick Start

### Prerequisites
- Java 17 or higher (Java 21 recommended)
- Maven 3.8+ (or use the included `./mvnw`)

### Quick Start (Zero Setup)
```bash
mvn spring-boot:run
```
Or on Windows PowerShell:
```powershell
.\mvnw.cmd spring-boot:run
```

Once running:
- **Backend API**: `http://localhost:8080/api`
- **Swagger Documentation**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **H2 Database Console**: [http://localhost:8080/h2-console](http://localhost:8080/h2-console)
- **Frontend**: Start it separately using the steps in section 6.

---

## 6. Frontend Application Architecture

The frontend is a standalone React application located in [`frontend/`](frontend/). The Spring Boot backend no longer packages or serves the UI.

### Component Structure
```
frontend/
├── package.json               # Node/Vite dependency configuration
├── vite.config.js             # Vite dev server with proxy to backend port 8080
├── index.html                 # Vite HTML entry point
├── src/
│   ├── main.jsx               # React DOM root mounting
│   ├── index.css              # Global modern CSS styling
│   ├── App.jsx                # Application state, routing, and notifications
│   └── components/
│       ├── Navbar.jsx         # Header navigation, brand, and role-aware auth controls
│       ├── EventCard.jsx      # Card display with capacity track and Reserve/Waitlist actions
│       ├── EventFilters.jsx   # Search by location and category filter dropdown
│       ├── MyBookings.jsx     # User dashboard with reservation badges and cancellation
│       ├── AdminBookings.jsx  # Global reservation inspection table for administrators
│       ├── AuthModal.jsx      # Modal for Sign In and Registration
│       └── CreateEventModal.jsx # Admin form to publish new events
```

### Running the Frontend

#### Local Vite server
```bash
cd frontend
npm install
npm run dev
```
The Vite server runs at `http://localhost:5173` and proxies `/api` requests to `http://localhost:8080`. For the EC2 deployment flow, see section 8.

---

## 7. Database Architecture & PostgreSQL Schema

### Default: H2 In-Memory Database
- **JDBC URL**: `jdbc:h2:mem:eventdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE`
- **Console URL**: [http://localhost:8080/h2-console](http://localhost:8080/h2-console)
- **User**: `sa`
- **Password**: *(empty)*

### PostgreSQL Schema Files
Development SQL scripts with sample data are provided in:
- `schema.sql` (located at the project root)
- `docker/init.sql` (mounted automatically in Docker Compose)

For a new production RDS database, use [`deployment/rds-schema.sql`](deployment/rds-schema.sql). It creates the application tables and indexes without deleting existing data or inserting sample accounts.

#### Schema Highlights:
- **`users` Table**: Encrypted BCrypt passwords, unique email index, role constraint (`USER`, `ADMIN`).
- **`events` Table**: Capacity tracking (`total_seats`, `available_seats`), category, location, and date range checks (`end_date_time > start_date_time`).
- **`bookings` Table**: Foreign keys to `users` and `events`, status constraints (`CONFIRMED`, `WAITLISTED`, `CANCELLED`), and FIFO promotion composite index (`event_id, status, booked_at, id`).

#### Manual import for local development only:
```bash
psql -U postgres -d eventdb -f schema.sql
```
The development dump contains `DROP TABLE` statements. Never run it against a production RDS database.

### Running with PostgreSQL Profile
```bash
DB_HOST=localhost DB_PORT=5432 DB_SSL_MODE=disable DB_NAME=eventdb \
DB_USERNAME=postgres DB_PASSWORD=postgres \
APP_JWT_SECRET=<strong-secret> APP_ADMIN_NAME="Production Admin" \
APP_ADMIN_EMAIL=admin@example.com APP_ADMIN_PASSWORD=<strong-password> \
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```
Configuration is stored in `src/main/resources/application-postgres.properties`. The PostgreSQL profile requires explicit credentials, requires SSL by default, and validates rather than automatically changing the database schema.

---

## 8. Docker & Containerized Setup

A multi-stage root `Dockerfile` builds only the Spring Boot backend. The root `docker-compose.yml` is a local development stack containing PostgreSQL and the backend; the frontend runs separately from [`frontend/`](frontend/).

### Start the Stack
```bash
docker compose up --build -d
```
This local-only setup boots:
1. `postgres`: PostgreSQL 16 container, initialized with `docker/init.sql`.
2. `app`: Spring Boot API container running on port `8080` with the `postgres` active profile.

Run the frontend separately with `cd frontend; npm install; npm run dev`.

### Stop the Stack
```bash
docker compose down
```

### AWS deployment: public frontend EC2, private backend EC2s, and RDS

The intended request/data path is:

```text
Browser --HTTPS--> public frontend EC2 (Nginx + React static files)
                           |
                           +-- /api/* over VPC --> internal load balancer
                                                   --> private backend EC2 instances
                                                        --> private RDS for PostgreSQL
```

The frontend uses same-origin relative `/api` URLs. Nginx forwards those API requests over the VPC to an **internal** load balancer. The browser never connects to RDS, and neither the backend EC2 instances nor RDS need public IPs.

1. **Network and security groups**
   - Put RDS and backend EC2 instances in private subnets. Create an internal load balancer for the backend EC2 target group.
   - Put an internet-facing ALB with an HTTPS listener and ACM certificate in front of the frontend EC2, and allow frontend EC2 inbound HTTP only from that ALB security group. If serving directly from the EC2 instead, configure TLS on the host and expose only HTTPS; the provided Nginx container listens on HTTP port `80` and must sit behind a TLS terminator.
   - Restrict administrator SSH to trusted source IPs only. Permit frontend EC2 outbound traffic to the internal load balancer on its backend listener port.
   - Internal load balancer security group: allow its listener port from the frontend EC2 security group only.
   - Backend EC2 security group: allow application port `8080` from the internal load balancer security group only.
   - RDS security group: allow PostgreSQL port `5432` from the backend EC2 security group only. Do not allow public ingress to RDS.
2. **Prepare the database**: create a PostgreSQL RDS database and a restricted application DB user. From a host with VPC access, apply [`deployment/rds-schema.sql`](deployment/rds-schema.sql) once to a new/empty database using the application DB user (so it owns the tables):
   ```bash
   psql "host=<rds-endpoint> port=5432 dbname=<database-name> user=<application-db-user> sslmode=require" \
     -f deployment/rds-schema.sql
   ```
   The script creates the tables and indexes without dropping or seeding data. Do **not** apply the existing `schema.sql` to production: that development dump contains `DROP TABLE` statements and sample accounts/bookings.
3. **Run the backend**: clone the project to each private backend instance. Copy [`deployment/backend.env.example`](deployment/backend.env.example) to `deployment/backend.env`, replace all placeholders, and restrict the file to root (`sudo chmod 600 deployment/backend.env`). This real environment file is git-ignored. Prefer fetching secret values from AWS Secrets Manager or Parameter Store using the instance role rather than committing them to the repository. Keep the same JWT secret on every backend instance. Start the backend:
   ```bash
   docker compose -f deployment/backend-compose.yml up --build -d
   ```
   Build access requires the private EC2 instances to reach Maven Central (for example through a NAT gateway). `DB_SSL_MODE` defaults to `require`; configure the RDS CA and `verify-full` if you require certificate hostname verification. Do not expose port `8080` except to the internal load balancer security group.
4. **Run the frontend**: clone the project to the public frontend EC2, then build and start Nginx with the private backend load balancer:
   ```bash
   BACKEND_UPSTREAM=http://<internal-load-balancer-dns>:8080 \
     docker compose -f deployment/frontend-compose.yml up --build -d
   ```
   The frontend EC2 must be able to reach the internal load balancer over the VPC. Serve the public site over HTTPS via the public ALB. If the API is instead exposed at a separate browser-facing origin, build with `VITE_API_BASE_URL=https://<public-api-domain>` and set `APP_CORS_ALLOWED_ORIGINS` on the backend to the exact frontend origin.
5. **Verify**: set the backend target group's health-check path to `/api/hello` (it returns HTTP 200). Open the public frontend URL and test event loading, login, booking, and cancellation. Confirm RDS is not publicly accessible. Never put RDS connection details in frontend code or expose the internal load balancer publicly.

---

## 9. OpenAPI Documentation & Client SDK Snippet

### Interactive Documentation
- **Swagger UI**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **OpenAPI 3.0 JSON**: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

### Client SDK Snippet
A standalone TypeScript/JavaScript API client SDK is available in [`client-sdk/event-client.ts`](client-sdk/event-client.ts).

#### Example Usage:
```typescript
import { EventManagementApiClient } from './client-sdk/event-client';

const client = new EventManagementApiClient('http://localhost:8080');

async function main() {
  // 1. Authenticate
  const auth = await client.login({
    email: 'alice@example.com',
    password: 'UserPass123!'
  });
  console.log('Logged in as:', auth.user.name);

  // 2. Browse Events with Filters
  const events = await client.getEvents({
    category: 'TECHNOLOGY',
    page: 0,
    size: 10
  });
  console.log(`Found ${events.totalElements} events.`);

  // 3. Book Seat (or join waitlist)
  const booking = await client.bookEvent(1);
  console.log('Booking status:', booking.status);

  // 4. View My Bookings
  const myBookings = await client.getMyBookings();
  console.log('My active bookings:', myBookings.content);
}
```

---

## 10. Authentication & Initial Administrator Setup

### Seeded Administrator
On application startup, `DataLoader` automatically provisions the default administrator account if none exists:
- **Email**: `admin@eventmanagement.com`
- **Password**: `Admin@1234`
- **Role**: `ADMIN`

### Environment Overrides (Production)
```bash
export APP_ADMIN_NAME="Production Admin"
export APP_ADMIN_EMAIL=admin@yourdomain.com
export APP_ADMIN_PASSWORD="<strong-unique-password>"
export APP_JWT_SECRET="<high-entropy-stable-secret>"
```
The PostgreSQL profile requires these values and does not use the local default credentials. Store production secrets in AWS Secrets Manager/Parameter Store, and use the same JWT secret on each backend instance.

---

## 11. Complete REST API Catalog

### A. Authentication Endpoints
- `POST /api/auth/register` - Register a new user (`ROLE_USER`).
- `POST /api/auth/login` - Authenticate with email/password and obtain JWT.

### B. Event Management Endpoints
- `GET /api/events` - List events with pagination and filtering (`category`, `location`, `startDateFrom`, `startDateTo`).
- `GET /api/events/{id}` - Fetch single event details.
- `POST /api/events` - Create an event (`ADMIN` only).
- `PUT /api/events/{id}` - Update event details (`ADMIN` only; cannot lower `totalSeats` below confirmed bookings).
- `DELETE /api/events/{id}` - Delete event (`ADMIN` only; returns `409 Conflict` if active bookings exist).

### C. Booking Endpoints
- `POST /api/bookings/events/{eventId}` - Reserve seat or join waitlist (`USER` authenticated).
- `DELETE /api/bookings/{bookingId}` - Cancel booking and trigger FIFO promotion (`USER` own booking or `ADMIN`).
- `GET /api/bookings/me` - View current user's bookings.
- `GET /api/bookings` - View all platform bookings (`ADMIN` only; supports filtering by `eventId` and `status`).

---

## 12. RFC 7807 Standard Error Responses

Errors return standard RFC 7807 `ProblemDetail` structures:
```json
{
  "status": 400,
  "title": "Validation Failed",
  "detail": "One or more request fields failed validation",
  "fieldErrors": {
    "email": "must be a valid address (e.g. user@example.com)",
    "endDateTime": "Event end date/time must be strictly after start date/time"
  },
  "path": "/api/events",
  "timestamp": "2026-10-29T10:00:00"
}
```

---

## 13. End-to-End Verification Workflow

1. Start backend: `mvn spring-boot:run`
2. Start the frontend separately: `cd frontend; npm install; npm run dev`
3. Open frontend: `http://localhost:5173/`
4. Sign in using the local-only `admin@eventmanagement.com` / `Admin@1234`.
5. Click `+ Create Event` with `totalSeats: 1`.
6. Log out and register a new user `user1@example.com`.
7. Click `Reserve Seat` -> Booking status is `CONFIRMED`.
8. Register second user `user2@example.com`.
9. Click `Join Waitlist` -> Booking status is `WAITLISTED`.
10. Log in as `user1@example.com`, navigate to `My Bookings`, and click `Cancel`.
11. Log in as `admin@eventmanagement.com` and inspect `Admin: All Bookings`:
    - `user1` booking is `CANCELLED`.
    - `user2` booking has been automatically promoted to `CONFIRMED`.

---

## 14. Automated Testing Suite

The test suite covers unit, integration, security, and concurrency requirements:

| Test Class | Focus Area |
| :--- | :--- |
| `AuthenticationIntegrationTest` | Registration, password hashing, duplicate detection, JWT validation, role authorization |
| `EventIntegrationTest` | Event CRUD, admin permissions, category/location/date filtering, pagination, cross-field validation |
| `BookingWorkflowIntegrationTest` | Seat reservation, waitlisting, duplicate booking guard, ownership enforcement, FIFO promotion |
| `BookingConcurrencyIntegrationTest` | 10 simultaneous threads competing for 1 seat using `CountDownLatch`, verifying zero overbooking |

### Running Tests
```bash
mvn test
```

---

## 15. Monitoring, Prometheus Metrics & Grafana

- **Actuator Health**: `http://localhost:8080/actuator/health`
- **Prometheus Metrics**: `http://localhost:8080/actuator/prometheus`
- **Grafana Dashboard JSON**: A ready-to-import dashboard is located in [`monitoring/grafana-dashboard.json`](monitoring/grafana-dashboard.json) providing JVM heap metrics, request latency percentiles, and booking rate counters.

---

## 16. Submission & Interview Guide

- **GitHub Submission**: When pushing to your GitHub repository, ensure you invite **`iks-hiring`** as a collaborator to view the repository.
- **ZIP Submission**: If submitting via ZIP file, the project contains all necessary source files, `schema.sql`, `Dockerfile`, `docker-compose.yml`, and `frontend/` single-page application.
- **Zero-Dependency Startup**: Anyone reviewing this submission can run the full application with a single command (`mvn spring-boot:run` or `docker compose up --build`) without any manual database installation or frontend build steps.
