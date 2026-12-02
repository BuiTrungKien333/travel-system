# Local Demo Data

Run `.\scripts\Prepare-WeGo-Demo.ps1` after the backend is up and Flyway migrations have completed. The script seeds idempotent (`ON CONFLICT DO NOTHING`) demo SQL from `backend/src/main/resources/db/demo/` into local PostgreSQL.

## Demo Accounts

| Account | Password | Role | Notes |
| :--- | :--- | :--- | :--- |
| `wego@travel.com` | `12345678` | `USER` | Primary verified demo account (owns 4 trips below) |
| `admin@travel.com` | `12345678` | `ADMIN` | Verified account for the local Admin console |
| `demo.user02@example.com` – `demo.user50@example.com` | `DemoTravel!2026` | `USER` | Ownership & empty-state test accounts |

## Seeded Dataset Overview

- **Volume:** 51 accounts (50 USER and 1 ADMIN), 50 `trips` (13 `COMPLETED`, 13 `ACTIVE`, 12 `READY`, 12 `PLANNING`), 50 `places` across 7 regions (Đà Nẵng, Đà Lạt, Hà Giang, Sa Pa, Hội An, Phú Quốc, Huế), 150 `trip_places`, 38 `itineraries`, 114 `itinerary_items`, 50 `memories`, 100 `media`.
- **Primary Account Trips (`wego@travel.com`):**

| Trip | Initial Status | Places | Memories | Media |
| :--- | :--- | :---: | :---: | :---: |
| Đà Nẵng — Kỷ niệm mùa biển | `COMPLETED` | 3 | 3 | 6 |
| Đà Lạt — Cuối tuần xanh | `ACTIVE` | 3 | 2 | 4 |
| Hà Giang — Hẹn ngày lên đường | `READY` | 3 | 0 | 0 |
| Đà Nẵng — Kế hoạch trở lại | `PLANNING` | 3 | 0 | 0 |

> **Note:** Seeded coordinates and opening hours are reference data for local testing; re-running the script preserves existing edits.
