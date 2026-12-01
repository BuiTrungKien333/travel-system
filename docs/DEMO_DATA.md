# Local Demo Data

Use the local demo dataset to exercise trip states, account isolation, and the Admin console. The preparation script loads SQL from `backend/src/main/resources/db/demo/` into the local PostgreSQL database.

## Prepare the local database

1. Start the backend from the repository root with `.\scripts\Start-Dev.ps1 -WithoutAi`.
2. Wait for Flyway to finish. With the default backend port, open `http://localhost:18081/actuator/health` and check that `status` is `UP`.
3. Keep the backend running. In another PowerShell terminal at the repository root, run:

```powershell
.\scripts\Prepare-WeGo-Demo.ps1
```

The script targets container `travel-postgres`, database `travel_db`, and database user `postgres` by default. If your local Compose setup uses different names, pass `-Container`, `-Database`, and `-User` as needed. If a SQL file fails, the script rolls back that file's transaction and reports its name. Check the database target and backend migration log before retrying.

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

## What to check

| Scenario | Account or data | Expected result |
| :--- | :--- | :--- |
| Trip list across states | Primary demo user | The list includes completed, active, ready, and planning trips. |
| Empty trip list | `demo.user50@example.com` | The trip list opens with an empty state. |
| Account isolation | Sign in as the empty-state user after opening a trip as the primary user. | The second user cannot load that trip. |
| Admin dashboard | Demo admin | The local Admin console opens after sign-in. |

## Rerun before a demo

The seed inserts use `ON CONFLICT DO NOTHING`. The separate preparation step adjusts selected demo records, including dates and statuses used for the active and upcoming trip scenarios. Run it before a walkthrough. For demos that depend on keeping manual edits to those records, use a separate trip you created for testing.

Seeded coordinates and opening hours are reference data for local testing. See the [demo walkthrough](./WEGO-V1-DEMO-GUIDE.md) for a longer rehearsal.
