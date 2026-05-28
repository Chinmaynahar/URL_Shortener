
# Scalable High-Performance Distributed URL Shortener Engine

An event-driven, distributed microservice ecosystem engineered to handle enterprise-grade throughput for URL shortening, custom alias generation, high-frequency redirections, and real-time analytics auditing. 

The architecture is explicitly designed to eliminate data-layer write contention and transactional database exhaustion using pre-computed token pools, an interconnected dual-tier caching framework, and a micro-batched distributed streaming ingestion pipeline.


# Ecosystem & Architectural Design

The platform decomposes operational responsibilities into three decoupled, specialized microservices communicating over a high-speed internal Docker bridge network:

1. **URL Shortener Core Service (Port 8080):** Manages the core business lifecycle. Validates long URLs, enforces strict rate-limiting policies per developer key, resolves custom alias collisions, and serves sub-millisecond redirect lookups using a coordinated **L1 Caffeine (In-Memory) + L2 Redis (Distributed)** caching infrastructure.
2. **Key Generation Service - KGS (Port 8081):** Completely separates unique ID token computation from the synchronous API request thread. Pre-allocates alphanumeric identifiers using Base-62 notation, buffers them in a high-speed Redis list structure, and listens to event-driven Kafka signals to asynchronously refill the pool from a MongoDB backup store when watermarks fall low.
3. **Analytics Tracking Service (Port 8082):** Processes incoming traffic telemetry out-of-band. When a redirect occurs, an tracking payload is instantly published to **Apache Kafka**. The analytics consumer collects these records into an memory buffer and runs highly optimized **MongoDB Bulk Operations** (`insertAll` raw click-stream logs and atomic `$inc` updates to plural `url_mappings` counters), entirely mitigating write locks.


# Empirical Performance Benchmarks (k6 Under Load)

The system was verified under extreme workloads using standalone `k6` performance test scripts. Thanks to memory-buffered write loops and multi-tier read-caching, the system maintained a **100% request success rate** across all stress cycles.

# 1. High-Concurrency Redirection & Analytics Stream (50 Max VUs)
*Simulates intense traffic hitting popular shortened redirects to test cache hits and event ingestion rates.*

* **Total Successful Requests:** 45,366
* **Aggregated Throughput Rate:** **565.80 requests/sec**
* **Average Response Latency:** 3.72 ms
* **95th Percentile Response Time (p95):** **7.89 ms** *(Threshold constraint: p(95) < 150ms)*
* **HTTP Failure Rate:** 0.00% (0 errors out of 45,366 calls)

# 2. High-Stress URL Shortening & Alias Provisioning (150 Max VUs)
*Simulates massive client ingestion requesting randomized hashes and custom semantic paths.*

* **Total Successful Requests:** 109,796
* **Aggregated Throughput Rate:** **365.74 requests/sec**
* **Average Response Latency:** 17.13 ms
* **95th Percentile Response Time (p95):** **26.93 ms** *(Threshold constraint: p(95) < 400ms)*
* **HTTP Failure Rate:** 0.00% (0 errors out of 109,796 calls)


# Interactive Postman Workspace & API Collection

The entire lifecycle suite is completely documented and exposed through a public Postman workspace. It includes complex pre-request security assertions and automated response parse scripts.

🔗 **Official Postman Access Link:** [URL Shortener Ecosystem Remote Workspace](https://cn22-2292.postman.co/workspace/URLShortener~42297d52-d54f-4fdc-8e93-73b61926d087/collection/41341913-1df04cfa-265c-4895-ad91-cf90328d6035?action=share&creator=41341913)


# Prerequisites & Environmental Configuration

To run the unified environment launch scripts locally on your machine, verify the following are fully updated:
* **Operating System:** Windows 10/11 (with administrative privileges)
* **Java Virtual Machine:** OpenJDK 17 or higher (Java 24+ recommended)
* **Build Tooling:** Apache Maven 3.8+ installed and mapped to your system `PATH`
* **Virtualization Core:** Docker Desktop running with the Linux Container backend engine active


# Quick-Start Deployment Guide

The entire microservice container compilation, environment assembly, and node network initialization are fully automated through a custom host orchestration script: **`setup.bat`**.

# Step 1: Run the Automation Build Script
Open an administrative Command Prompt or PowerShell window at the root directory of the project, and run:

```powershell
.\setup.bat
```

The script will automatically perform the following steps:
1. Clean out legacy build distributions and cross-compile all 3 services into target deployment binary files while bypassing integration host errors (`mvn clean package -DskipTests`).
2. Hard-stop any lingering network interfaces, old container volumes, or hanging infrastructure elements (`docker compose down`).
3. Disregard stale image states to build fresh images directly from your newest code configurations (`docker compose build --no-cache`).
4. Provision the internal network mesh and boot all 5 infrastructure dependencies concurrently: **MongoDB Server**, **Redis Cluster Cache**, **Apache Kafka + Zookeeper Brokers**, and the standalone Java services.

### Step 2: Confirm Container Orchestration Health
Once the terminal returns execution control, check the state of your live nodes by running:

```powershell
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
```

Ensure that the main components are communicating seamlessly over their assigned local loop ports:
* **`url-shortener-core`** -> `http://localhost:8080`
* **`kgs-service`** -> `http://localhost:8081`
* **`analytics-service`** -> `http://localhost:8082`

---


##  Database Inspection Quick-Reference (mongosh)

To trace data state synchronizations or verify that your Kafka stream consumer is processing write batches correctly, connect directly into your live MongoDB data instance:

```bash
docker exec -it <YOUR_MONGO_CONTAINER_NAME> mongosh urlshortener
```

Run these diagnostic commands inside the active shell:

```javascript
// 1. Verify that the analytics consumer has written raw logs to the clicks collection
db.clicks.countDocuments();

// 2. Fetch the top 3 entry details inside the click event tracking stream
db.clicks.find().sort({ timestamp: -1 }).limit(3);

// 3. Confirm that the atomic increment bulk loop is correctly updating the primary mapping document
db.url_mappings.find({ "shortCode": "my-custom-link" }, { shortCode: 1, clicks: 1, _id: 0 });
```
