<div align="center">

# 🧭 WeGo

### AI-Assisted Travel Planning, Route Optimization & Itinerary Management Platform

**Plan smarter trips across Vietnam with Held–Karp route optimization, hybrid RAG grounded in an approved place catalog, live weather forecasts, turn-by-turn navigation, and persistent travel journals.**

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.0-6DB33F?style=flat-square&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17%20%2B%20pgvector-336791?style=flat-square&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Next.js](https://img.shields.io/badge/WeGo%20Admin-Next.js-000000?style=flat-square&logo=nextdotjs&logoColor=white)](https://nextjs.org/)
[![Expo](https://img.shields.io/badge/Mobile-Expo%20SDK%2057-000020?style=flat-square&logo=expo&logoColor=white)](https://github.com/BuiTrungKien333/travel-mobile-ui)
[![Backend Tests](https://img.shields.io/badge/Backend%20Tests-629%20Passing-21B5C3?style=flat-square&logo=junit5&logoColor=white)](#-testing--quality)

**English** · [Tiếng Việt](./README.vi.md)

[Quick Start](#-quick-start) · [Visual Showcase](#-visual-showcase) · [Engineering Highlights](#-engineering-highlights) · [Architecture](#-system-architecture) · [Postman Collections](./postman) · [Mobile App Repo](https://github.com/BuiTrungKien333/travel-mobile-ui)

</div>

---

## 🚀 Quick Start

### Prerequisites
- **Windows:** Git, **Java 21**, **PowerShell 7**, and **Docker Desktop** (running).
- **Node.js** (required only if launching the Expo Web / Mobile or Next.js Admin UI).

### 1. Clone, Generate Local Secrets & Start Backend
Run in PowerShell from your workspace directory:

```powershell
git clone https://github.com/BuiTrungKien333/travel-system.git
cd travel-system

.\scripts\Start-Dev.ps1 -WithoutAi
```

The dev script creates `.env` and generates JWT keys on first run. PostgreSQL uses the local defaults, and MongoDB telemetry is opt-in. [Optional environment settings](./.env.example)

> **Tip:** To enable live Gemini AI RAG & Copilot features, configure `GEMINI_API_KEY` in `.env` and start without `-WithoutAi`. See [postman/RAG-Live.md](./postman/RAG-Live.md) for the live RAG walkthrough.

### 2. Seed Demo Data
Once the [Health Check](http://localhost:18081/actuator/health) reports `UP`, open a second terminal in the repo root and run:

```powershell
.\scripts\Prepare-WeGo-Demo.ps1
```

### 3. Explore APIs & Client Apps
- **Swagger UI:** Open [http://localhost:18081/swagger-ui/index.html](http://localhost:18081/swagger-ui/index.html) and authenticate via `POST /api/v1/auth/login` with **`wego@travel.com`** / **`12345678`** (see [docs/DEMO_DATA.md](./docs/DEMO_DATA.md)). Copy `data.accessToken` into **Authorize**, then call `GET /api/v1/trips`. See the [OpenAPI JSON](http://localhost:18081/v3/api-docs).
- **Postman / Bruno Collections:** Import directly from [`./postman`](./postman):
  - `WeGo.postman_collection.json` — Core travel, itinerary & journal APIs
  - `WeGo.TSP.postman_collection.json` — Held–Karp route optimization flows
  - `WeGo.RAG-live.postman_collection.json` — Live AI RAG indexing & retrieval flows
- **WeGo Admin Console:** Open [Admin login](http://localhost:3001/admin/login) after starting the [Admin app](./frontend-web/admin/README.md). Local demo credentials are `admin@travel.com` / `12345678`.
- **Mobile / Expo Web App:** Runs at [http://localhost:8082](http://localhost:8082) via `npm run web` in [BuiTrungKien333/travel-mobile-ui](https://github.com/BuiTrungKien333/travel-mobile-ui).

---

## 📸 Visual Showcase

### Mobile App (Expo / React Native)

| AI Itinerary Input |                    AI Draft Preview & Mapbox Route                     |                           Live GPS Navigation                            |
| :---: |:----------------------------------------------------------------------:|:------------------------------------------------------------------------:|
| <img src="./screenshot/nhapyeucau.png" alt="AI Itinerary Planner" width="240" /> | <img src="./screenshot/goiy.jpg" alt="AI Draft Preview" width="240" /> | <img src="./screenshot/gps.jpg" alt="Live GPS Navigation" width="240" /> |

### WeGo Admin Console (Next.js)

|                              Operations Dashboard                               | AI RAG Knowledge Base, Telemetry & Health Check |
|:-------------------------------------------------------------------------------:| :---: |
| <img src="./screenshot/dashboard.png" alt="WeGo Admin Dashboard" width="420" /> | <img src="./screenshot/dashboard2.png" alt="AI RAG Knowledge Base and Telemetry" width="420" /> |

---

## ⚡ Engineering Highlights

WeGo goes beyond standard CRUD by implementing production-oriented algorithms, fault-tolerant AI retrieval, and concurrency-safe workflows:

| Area | Engineering Implementation |
| :--- | :--- |
| **🗺️ Exact Route Optimization (`Held–Karp DP`)** | Solves daily stop sequencing in $O(n^2 \cdot 2^n)$ (up to 16 stops) over real road-duration matrices from **Mapbox Matrix API**. Locks already checked-in stops as a fixed prefix and only proposes a new order when neither total travel time nor distance increases. |
| **🤖 Catalog-grounded Hybrid RAG** | Combines PostgreSQL 17 Full-Text Search (`unaccent` + `websearch_to_tsquery`) with `pgvector` cosine similarity (`768-dim` Gemini embeddings), merged via **Reciprocal Rank Fusion ($k=60$)**. Validates `SHA-256` `content_hash` to ignore stale embeddings and gracefully degrades to lexical search if Gemini is unavailable. |
| **🛡️ Itinerary Rule Engine & AI Copilot** | Evaluates single-day and multi-day schedules against opening hours, outdoor weather hazards (**Open-Meteo**), tight transit buffers, and 6-hour inter-day rest rules before generating contextual adjustments (with deterministic rule-based fallback). |
| **🔒 Concurrency & Reliability Patterns** | Enforces **Optimistic Locking** (`version` + itinerary timestamp checks) on trip mutations, **Transactional Outbox** for async AI telemetry sync to MongoDB, idempotent trip completion, `upload_hash` media deduplication, and durable Cloudinary deletion receipts (`media_deletions`) with retry. |
| **🧪 Automated Verification** | Verified with **629/629** passing Backend tests (JUnit + Spring Boot Test + Testcontainers PostgreSQL/pgvector), **590+** Mobile tests, **17/17** Admin unit tests, and Playwright E2E coverage. |

---

## 🏗️ System Architecture

WeGo is designed as a **modular layered monolith** in Spring Boot 4.1 (Java 21) exposing REST APIs to two independent frontends: the **Expo Mobile/Web** traveler app and the **Next.js WeGo Admin** BFF console. **PostgreSQL 17 + `pgvector`** serves as the single transactional source of truth (trips, itineraries, approved place catalog, 768-dim embeddings, outbox events), while **MongoDB** stores optional AI execution telemetry synced asynchronously via the **Transactional Outbox** pattern.

![WeGo System Architecture](./diagram/kientruchethong-wego.png)

### Key Architectural Decisions

| Decision | Rationale |
| :--- | :--- |
| **PostgreSQL 17 + `pgvector` Unified Store** | Keeps transactional catalog state (`approved`, `archived_at`), Full-Text Search, and vector similarity in one ACID database—eliminating cross-database drift between place edits and embeddings. |
| **Transactional Outbox → MongoDB** | Decouples AI execution telemetry writes from core itinerary transactions so MongoDB latency or downtime never blocks trip planning. |
| **BFF Pattern for WeGo Admin** | Next.js Route Handlers hold JWTs in `HttpOnly` (`SameSite=Strict`) cookies with CSRF `Origin` checks and single-flight refresh, preventing token exposure to browser JavaScript. |
| **External Calls Outside DB Locks** | Mapbox, Open-Meteo, Gemini, and Cloudinary calls execute before transactional writes; writes re-verify entity `version` inside the transaction. |

### AI RAG Retrieval Pipeline (Intent → Candidate Places)

Every AI-generated itinerary draft is grounded strictly in approved internal catalog entries (`approved = true`, `source = 'INTERNAL'`, `archived_at IS NULL`) through a 4-stage pipeline: **Intent Conflict Detection** (`TravelIntentService`) → **Query & Province Normalization** (`QUERY_WORDS`, `canonicalProvinceName`) → **Parallel Hybrid Search** (PostgreSQL `unaccent` FTS + `pgvector` 768d cosine with `SHA-256` `content_hash` staleness guard) → **Reciprocal Rank Fusion ($k=60$)**, tag exclusion, and automatic lexical fallback.

![WeGo AI RAG Flow](./diagram/wego-rag-flow.png)

> 📂 Additional backend modularity, async data flow, and Docker deployment diagrams are available in [`./diagram`](./diagram).

---

## 🛠️ Tech Stack

| Layer | Technologies | Role in System |
| :--- | :--- | :--- |
| **Backend Core** | Java 21, Spring Boot 4.1.0, Spring Security (JWT), Maven, SpringDoc OpenAPI | Modular REST API, RBAC + ownership guards, optimistic locking, background schedulers |
| **AI & Optimization** | Gemini API (`embedContent` 768d + LLM), Custom Held–Karp DP Solver, Rule Engine | Hybrid RAG grounding, itinerary allocation, exact daily TSP routing, AI Copilot |
| **Data & Persistence** | PostgreSQL 17, `pgvector`, Flyway, MongoDB | ACID domain storage, vector similarity, versioned schema migrations, AI telemetry |
| **Admin Console** | Next.js (App Router), TypeScript, Playwright | BFF admin portal for user RBAC, catalog moderation, RAG indexing & health monitoring |
| **Mobile / Web Client** | React Native 0.86, Expo SDK 57, React 19.2, Expo Router, TanStack Query, Zustand | Cross-platform traveler app ([travel-mobile-ui](https://github.com/BuiTrungKien333/travel-mobile-ui)) |
| **External Services** | Mapbox Directions & Matrix, Geoapify Navigation, Open-Meteo, Cloudinary | Real road-duration matrices, GPS turn-by-turn, hourly weather, durable image storage |
| **DevOps & Testing** | Docker Compose, JUnit, Spring Boot Test, Testcontainers, Postman / Bruno | Reproducible local infra, real PostgreSQL/`pgvector` integration tests, API collections |

---

## 🔍 Technical Deep-Dives

<details>
<summary><b>1. AI RAG Hybrid Search & Graceful Degradation Matrix</b></summary>

| Mode (`PlaceSearchResponse.retrievalMode`) | Trigger Condition | `fallbackReason` | System Behavior |
| :--- | :--- | :--- | :--- |
| `HYBRID` | Semantic results are available for fusion with lexical results | `null` | Merges top 40 + 40 candidates via RRF `1 / (60 + i + 1)` |
| `LEXICAL_ONLY_NO_CURRENT_EMBEDDINGS` | `semantic.isEmpty()` (missing vectors or stale `content_hash`) | `NO_CURRENT_EMBEDDINGS` | Serves ranked PostgreSQL Full-Text candidates |
| `LEXICAL_FALLBACK_EMBEDDING_UNAVAILABLE` | `GeminiEmbeddingClient` throws `AppException` / `AiCallFailure` | `failure.reason()` or `EMBEDDING_UNAVAILABLE` | Degrades gracefully to lexical retrieval without breaking planning |

</details>

<details>
<summary><b>2. Itinerary Rule Engine & AI Copilot Warning Catalog</b></summary>

| Rule Group | Warning Codes | Detection Condition |
| :--- | :--- | :--- |
| **Opening Hours** | `CLOSING_TIME_CONFLICT`, `UNVERIFIED_HOURS` | Stop closed, visit outside opening window, or unverified schedule |
| **Outdoor Weather** | `HAZARDOUS_WEATHER`, `ADVERSE_WEATHER` | Adverse/hazardous Open-Meteo forecast at stop time |
| **Transit & Density** | `TIGHT_TRANSIT_TIME`, `OVERLOADED_SCHEDULE` | Insufficient transit buffer or daily stop density over threshold |
| **Multi-Day Rest** | `SCHEDULE_COLLISION`, `INSUFFICIENT_REST_TIME` | Day overlap or inter-day rest window under 6 hours |

</details>

<details>
<summary><b>3. Spring Profiles & Runtime Modes</b></summary>

| Profile | Purpose |
| :--- | :--- |
| `dev` | Local development with PostgreSQL 17, external integrations, and full AI planning endpoints |
| `planning-ai` | Enables trip-bound AI draft creation and Copilot flows outside `dev` |
| `rag-demo` | Isolated AI RAG catalog indexing and retrieval demo profile (`.\scripts\Start-RagDemo.ps1`) |

</details>

---

## 📁 Repository Structure

```text
travel-system/
├── backend/                # Java 21 / Spring Boot 4.1 modular layered monolith + Flyway migrations
├── frontend-web/admin/     # Next.js WeGo Admin BFF console (Dashboard, Users, Catalog, RAG)
├── docker/                 # PostgreSQL 17 (pgvector) & MongoDB Docker Compose configurations
├── postman/                # Postman & Bruno collections (Core, TSP, Live AI RAG)
├── diagram/                # Architecture, backend modularity, async outbox & RAG flow diagrams
├── docs/                   # Local demo data & MongoDB AI telemetry operational guides
├── scripts/                # PowerShell automation (Start-Dev, Start-RagDemo, Prepare-WeGo-Demo)
└── screenshot/             # Product screenshots for Mobile & WeGo Admin
```

### Backend Layout

```text
backend/
├── pom.xml
├── src/main/
│   ├── java/com/travel/               # Business packages
│   │   ├── auth/ and security/        # Authentication, JWT and authorization
│   │   ├── trip/ and itinerary/       # Trips, places and saved schedules
│   │   ├── planning/                  # AI itinerary planning and optimization
│   │   │   ├── retrieval/             # RAG catalog, embeddings and hybrid search
│   │   │   ├── draft/ and trip/       # Draft generation and application
│   │   │   └── algorithm/ and rule/   # Held–Karp and itinerary validation
│   │   ├── place/                     # Destinations and place catalog
│   │   ├── maps/ and weather/         # Routing, GPS and forecasts
│   │   ├── memory/ and media/         # Travel journal and image storage
│   │   └── admin/ and telemetry/      # Admin overview and MongoDB execution logs
│   └── resources/
│       ├── application*.yaml          # Spring configuration and profiles
│       └── db/
│           ├── migration/             # Versioned Flyway migrations
│           ├── rag/                   # RAG reference catalog
│           └── demo/                  # Local demo seed scripts
└── src/test/                          # JUnit and Testcontainers suites
```

---

## 🧪 Testing & Quality

All core business, concurrency, routing, and RAG retrieval paths are backed by automated test suites using real PostgreSQL + `pgvector` containers (via Testcontainers) and Playwright browser automation.

### Verification Commands

```powershell
# Backend (JUnit + Spring Boot Test + Testcontainers PostgreSQL/pgvector)
.\backend\mvnw.cmd -f backend/pom.xml -B -ntp test

# WeGo Admin Unit & Browser E2E
npm --prefix frontend-web/admin test
npm --prefix frontend-web/admin run test:e2e
```

### Latest Verified Results (`2026-12-01`)

| Suite | Scope | Result |
| :--- | :--- | :--- |
| **Backend (`mvn -B -ntp test`)** | Auth/RBAC, optimistic locking, idempotency, Held–Karp optimality, Hybrid RAG & `pgvector`, Cloudinary lifecycle | **629 / 629** passing |
| **WeGo Admin Unit (`npm test`)** | BFF `HttpOnly` cookies, CSRF `Origin`, single-flight refresh, version conflicts, telemetry proxy | **17 / 17** passing |
| **WeGo Admin E2E (`test:e2e`)** | End-to-end admin workflows on Microsoft Edge (loopback fixture) | **10 / 12** passing *(2 tracked fixture/reload issues)* |
| **Mobile (`travel-mobile-ui`)** | Client domain logic, API contracts, auth session & UI flows | **590 / 595** passing *(5 new tests need RN Flow stub in Node)* |

---

## 🗺️ Roadmap & Known Limitations

- **Near-term:** Resolve the remaining 2 Playwright fixture/reload E2E checks and stub RN Flow imports for the 5 Node-based mobile optimization tests; complete full physical-device QA (GPS, camera, network handoff) with live Gemini keys.
- **Mid-term:** Verify opening hours and coordinates across more provinces. AI drafts currently support trips of 1–3 days.
- **Long-term:** Add external API latency/error observability (Mapbox, Open-Meteo, Gemini, Cloudinary) and conduct load testing.

---

## 📌 Version History

**v1.0.0 (Latest - 12/2026)**

---

## 📬 Author & Contact

- **Author:** Bùi Trung Kiên — [GitHub (@BuiTrungKien333)](https://github.com/BuiTrungKien333)
- **Email:** [buitrungkien2005qng@gmail.com](mailto:buitrungkien2005qng@gmail.com)
- **Zalo / Phone:** 0363 392 352
- **University:** Industrial University of Ho Chi Minh City (IUH)
- **Related Repository:** [WeGo Mobile & Expo Web App](https://github.com/BuiTrungKien333/travel-mobile-ui)
