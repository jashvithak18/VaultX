# VaultX: Enterprise Digital Banking Platform

VaultX is a production-grade, secure, and observable digital banking engine. It leverages modern backend double-entry ledgers, event-driven orchestration, rate-limiting locks, brute-force security controls, and a premium React-based dashboard.

---

## 🚀 Technology Stack

### Backend Banking Engine
*   **Core**: Spring Boot 3 (Java 17) & Spring Security
*   **Ledger Database**: PostgreSQL with schema tracking by Flyway Migrations
*   **Cache & Locks**: Redis (OTP tracking, double-transfer prevention locks)
*   **Messaging**: Apache Kafka (Audit logging and async inbox alerts distribution)
*   **Observability**: Spring Boot Actuator, Micrometer Prometheus metrics scrapers
*   **Build Tool**: Apache Maven

### Client Web Console
*   **Core**: React (Vite, TypeScript, Tailwind/Vanilla CSS)
*   **UX/UI Engine**: Framer Motion (page transitions) and Lucide-React icons
*   **API Client**: Axios with automatic JWT token rotation interceptors

---

## 🛠️ Prerequisites

Ensure you have the following installed on your host system:
*   Java Development Kit (JDK) 17 or higher
*   Node.js 18.x or higher & npm
*   Maven 3.9+
*   Docker & Docker Compose

---

## ⚙️ Environment Configuration

Both the frontend and backend load configuration dynamically to support containerization and cloud environments.

### Backend Configurations
You can override default settings in `application.yml` via the following environment variables:

| Variable | Description | Local Default |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | PostgreSQL connection JDBC URL | `jdbc:postgresql://localhost:5432/vaultx` |
| `SPRING_DATASOURCE_USERNAME` | Database username | `vaultx_user` |
| `SPRING_DATASOURCE_PASSWORD`| Database password | `vaultx_password` |
| `SPRING_REDIS_HOST` | Redis cache service IP/hostname | `localhost` |
| `SPRING_REDIS_PORT` | Redis cache service port | `6379` |
| `APP_SECURITY_JWT_SECRET` | Secret key for signing authorization JWTs | `dGhpcy1pcy1hLXNlY3...` |

### Frontend Configurations
*   `VITE_API_URL`: Points the Axios client to the backend REST URL (defaults to `http://localhost:8080/api/v1`).

---

## 📦 How to Run Locally

### 1. Spin up Infrastructure Services
Run docker-compose to launch PostgreSQL, Redis, Kafka, Prometheus, and Grafana:
```bash
docker-compose up -d
```

### 2. Build & Start the Backend Engine
Execute from the workspace root directory:
```bash
# Run backend unit tests
.\apache-maven-3.9.6\bin\mvn.cmd clean test

# Compile executable JAR artifact
.\apache-maven-3.9.6\bin\mvn.cmd package -DskipTests

# Launch Spring Boot application
cd backend
mvn spring-boot:run
```
The backend starts on port `8080`.

### 3. Build & Run the Web Console
Navigate to the frontend workspace:
```bash
cd frontend

# Install package dependencies
npm install

# Start local hot-reload development server
npm run dev

# Compile production-ready bundle
npm run build
```
Vite launches the hot-reload dashboard at `http://localhost:5173`.

---

## 📊 System Observability & Telemetry

*   **System Health Check**: Exposes dynamic health checks at [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
*   **Prometheus Metrics Scraper**: Raw metrics are exported in OpenMetrics format at [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus)
*   **Prometheus Console**: Reachable locally at `http://localhost:9090`
*   **Grafana Telemetry Dashboard**: Reachable locally at `http://localhost:3000`

---

## 🔒 Security Audit Rules Implemented
1.  **Double-Entry Reconciliations**: Ledger operations (credits/debits sum matching) run inside transactional sessions.
2.  **Brute-Force Login Lockout**: Limits failed authorizations to `3` attempts per account (tracked in Redis). Exceeding this locks the profile in the database.
3.  **Audited Login Sessions**: Audits and stores browser User-Agent headers and client IP addresses on successful or failed entry.
