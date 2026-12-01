<div align="center">

# 🛠️ WeGo Admin Console

### BFF Operations, Moderation & AI Knowledge Management Portal

[![Next.js](https://img.shields.io/badge/Next.js-15.5-000000?style=flat-square&logo=nextdotjs&logoColor=white)](https://nextjs.org/)
[![React](https://img.shields.io/badge/React-19.2-61DAFB?style=flat-square&logo=react&logoColor=black)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5.9-3178C6?style=flat-square&logo=typescript&logoColor=white)](https://www.typescriptlang.org/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind-3.4-06B6D4?style=flat-square&logo=tailwindcss&logoColor=white)](https://tailwindcss.com/)
[![Unit Tests](https://img.shields.io/badge/Unit%20Tests-17%20Passing-21B5C3?style=flat-square)](#-testing--verification)

[← Back to WeGo Main README](../../README.md) · [Quick Start](#-quick-start) · [Security & BFF](#-security--bff-architecture) · [Testing](#-testing--verification)

</div>

---

## 📸 Preview

| Operations Dashboard | AI RAG Knowledge Base, Telemetry & Health Check |
| :---: | :---: |
| <img src="../../screenshot/dashboard.png" alt="WeGo Admin Dashboard" width="420" /> | <img src="../../screenshot/dashboard2.png" alt="AI RAG Knowledge Base and Telemetry" width="420" /> |

---

## 🚀 Quick Start

Follow the [main Quick Start](../../README.md#-quick-start) to start the backend and seed the demo accounts. Use Node.js 22, as in [CI](../../.github/workflows/ci.yml).

```powershell
cd frontend-web/admin
npm ci
npm run dev
```

Open [Admin login](http://localhost:3001/admin/login) and sign in with **`admin@travel.com`** / **`12345678`** on the local demo database.

For custom ports or a production build, copy `.env.example` to `.env.local` and set the server-only `BACKEND_URL` and `ADMIN_ORIGIN`. `ADMIN_ORIGIN` must match the browser origin.

### Check the local connection

The browser opens the Next.js console on port `3001`. The console's BFF forwards requests to the backend on port `18081` by default. Check the backend and the login page separately when starting both services.

Run the following commands in a second PowerShell terminal while the backend and console are running.

```powershell
(Invoke-RestMethod http://127.0.0.1:18081/actuator/health).status
(Invoke-WebRequest http://localhost:3001/admin/login).StatusCode
```

Expect `UP` from the backend and HTTP `200` from the login page. The second check can succeed even when the browser cannot sign in, because the login screen is served by Next.js.

| Setting | Local default | When to change it |
| :--- | :--- | :--- |
| `BACKEND_URL` | `http://127.0.0.1:18081` | Set it to the origin where the backend actually listens. |
| `ADMIN_ORIGIN` | `http://localhost:3001` | Match the exact scheme, hostname and port used to open the console. |
| Browser entry point | `http://localhost:3001/admin/login` | Keep the `/admin` base path when changing host or port. |

Use an origin for each environment variable. For example, keep `/admin/login` in the browser URL and use only `http://localhost:3001` in `ADMIN_ORIGIN`. Restart the Next.js process after editing `.env.local`. Use the same hostname throughout a session so requests and cookies use the configured origin.

### Run a local production build

Use this mode when a change needs to be checked with the same build and start commands used for production. Keep the local backend running. From `frontend-web/admin`, create the environment file if it is missing:

```powershell
if (-not (Test-Path .\.env.local)) {
  Copy-Item .\.env.example .\.env.local
}
npm run build
npm start
```

Open `http://localhost:3001/admin/login` in the browser. In production mode the server requires both `BACKEND_URL` and `ADMIN_ORIGIN` to be set explicitly. The server accepts HTTP for loopback hosts. Other hosts require HTTPS.

### Pick the right URL

| I want to check | URL with the default local ports |
| :--- | :--- |
| Start an admin session | `http://localhost:3001/admin/login` |
| Check backend availability | `http://127.0.0.1:18081/actuator/health` |
| Open operational statistics | `http://localhost:3001/admin/dashboard` |
| Review account roles and locks | `http://localhost:3001/admin/users` |
| Manage the place catalog | `http://localhost:3001/admin/places` |
| Review retrieval coverage and AI executions | `http://localhost:3001/admin/knowledge` |

The four workspace pages require an active admin session. Signing in successfully opens the Dashboard. Use the menu to reach the other pages during a demo.

---

## 🔒 Security & BFF Architecture

WeGo Admin uses Next.js App Router Route Handlers as a **Backend-for-Frontend (BFF)** layer so browser JavaScript never touches raw JWT credentials:

- **Cookie-Only Sessions:** Access and refresh tokens live strictly in `HttpOnly`, `SameSite=Strict` cookies (`Secure` under HTTPS).
- **CSRF & Proxy Hardening:** Mutating BFF routes enforce `Origin` validation against `ADMIN_ORIGIN`, allowlisted backend paths, body-size limits, `no-store` headers, and redirect blocking.
- **Cross-Tab Token Safety:** Single-flight refresh with **Web Locks** prevents concurrent token rotation races across tabs; **BroadcastChannel** synchronizes login/logout state.
- **Optimistic Concurrency:** Account role/lock updates and catalog moderation pass entity `version` and refuse silent overwrites on `409` conflicts.

---

## 🧩 Modules & BFF Routes

| Console Route (`/admin/...`) | BFF API (`/admin/api/...`) | Capabilities |
| :--- | :--- | :--- |
| `/login` | `/auth/login`, `/auth/session`, `/auth/refresh`, `/auth/logout` | Admin-only sign-in (revokes tokens if non-admin), session restore, logout |
| `/dashboard` | `/overview`, `/telemetry`, `/integrations/health`, `/integrations/health/check` | KPIs, trip/user growth, top destinations, MongoDB AI telemetry & provider health |
| `/users` | `/users`, `/users/[id]` | Search, pagination, role promotion (verified emails only), account lock/unlock |
| `/places` | `/catalog`, `/catalog/[id]`, `/catalog/[id]/restore`, `/catalog/upload`, `/catalog/provinces` | Manage place records, images, review status and archived places |
| `/knowledge` | `/knowledge`, `/knowledge/search`, `/knowledge/index` | AI RAG embedding coverage, search preview and re-indexing |

## Try the console

Use a local demo database and a test account or place for operations that modify data.

### Sign in and navigate

1. Open `/admin/login` directly. Use the configured admin email and password.
2. Use the eye button to reveal or hide the password. On a keyboard, tab to the button and press Enter or Space.
3. Sign in and choose a page from the menu. The highlighted link follows the active page.
4. Sign out from the top bar and try opening `/admin/users` directly. The console should return you to sign-in.

### Read the Dashboard

1. Change the reporting period between 7, 30 and 90 days. The card notes identify period-based values. Totals marked as current describe the latest snapshot.
2. Use the timestamp below the heading to identify when the statistics were captured. The console displays the time in the Vietnam time zone.
3. Look for the **Dữ liệu mẫu** label before quoting a chart. A real value of zero stays visible as zero.
4. Read the integration status before using provider data in a demo. The dashboard can still show other statistics when an individual provider is unavailable.

### Review an account

1. Open **Quản lý user** and search by name or email. Compare the result count with the rows shown.
2. Open **Quản lý** on a test account. The dialog displays the current account and role so you can verify the target before saving.
3. Change a test account's lock state or role and review the confirmation. Your own account is protected from these operations.
4. If the server reports a version conflict, reload the account, review the latest values and decide whether to make the change again.

### Review a place

1. Open **Quản lý địa điểm** and narrow the list by province, approval status or tag. Use **Xóa bộ lọc** to return to the default view.
2. Check the name, address, source link and verification fields before approving a place.
3. Use **Sửa** to open the record. A new place or an edited place enters the review workflow before it is made public.
4. Use **Lưu trữ** on a test record to exercise the confirmation. Find archived records with the status filter and use **Khôi phục** to return a place to pending review.

### Check the AI knowledge base

1. Open **Quản lý kho tri thức AI** and review the current embedding status in the catalog.
2. If your role allows it, use the search preview to check results for a destination and inspect the corresponding retrieval information.
3. Open **Cập nhật index** to review the confirmation. Confirm only when you intend to run indexing with the configured provider.
4. Open an execution in **Nhật ký thực thi AI** to review individual stages. Use the MongoDB status and pending synchronization count to understand gaps in the execution list.

### Check on a narrow screen

- The navigation appears above the content, with two columns on phones. The current page stays highlighted.
- The account, place, and AI knowledge tables present row details in stacked groups below 768 px. Review the inline field labels and verify that action buttons are visible without sideways scrolling.
- On a wider screen, check the same views as tables and compare the status and actions for the same records.
- While checking keyboard navigation, confirm that the active control has a visible focus ring and that you can dismiss a dialog without saving.

---

## 📁 Directory Structure

```text
frontend-web/admin/
├── src/
│   ├── app/
│   │   ├── (console)/      # Protected pages: dashboard, users, places, knowledge
│   │   ├── api/            # BFF Route Handlers: auth, users, catalog, knowledge, overview, telemetry, integrations
│   │   └── login/          # Admin sign-in page
│   ├── components/         # Shared layout, sidebar & UI primitives
│   ├── features/           # Feature modules (auth, overview, users)
│   ├── lib/                # Client helpers, query setup & validation schemas
│   └── server/             # Server-only BFF proxy, cookie & CSRF utilities
├── tests/                  # Unit tests (tsx) & Playwright browser E2E (tests/e2e/)
└── playwright.config.ts    # Edge headless E2E config (port 3101 + fixture :19091)
```

For UI work, start with [AdminShell](src/components/admin-shell.tsx) for navigation and the signed-in layout, [ConsolePageHeader](src/components/console-page-header.tsx) for page titles and their actions, and [console.css](src/components/console.css) for the shared console styles.

The [login form](src/features/auth/login-form.tsx) defines the sign-in layout. [AuroraBackground](src/features/auth/aurora-background.tsx) draws the waves on Canvas and redraws them when the layout size changes. The [global styles](src/app/globals.css) provide CSS waves as a fallback.

### Trace a request through the project

An Admin request usually starts with an interaction in `src/features`. The feature calls a client helper, which sends the request to a Next.js route under `/admin/api`. That route checks its inputs and forwards the request to Spring when applicable. The feature turns the result into the content you see or a message you can act on.

1. Start at the page that displays the problem. Record which filter, record or button you used.
2. Find the corresponding feature component under `src/features/auth`, `src/features/users` or `src/features/overview`.
3. Locate the client call in the feature's API module or hooks. Check which parameters the interaction sends.
4. Find the route handler under `src/app/api`. It defines the input validation and destination for that call.
5. Check the application error code in [errors.ts](src/lib/errors.ts) if the UI reports an error.

| Example | Start in the browser | Continue in the code |
| :--- | :--- | :--- |
| A direct link returns to sign-in | Open a workspace page in a signed-out tab. | Look at the console layout, session query and [SessionGate](src/features/auth/session-gate.tsx). |
| A place filter gives unexpected results | Record the selected status, province and tag. | Read the place screen, catalog hooks and [catalog route](src/app/api/catalog/route.ts). |
| A telemetry value is absent | Record the period and MongoDB status shown on the page. | Read the [telemetry panel](src/features/overview/telemetry.tsx) and [telemetry route](src/app/api/telemetry/route.ts). |
| Saving a record reports a conflict | Record the displayed message and refresh the affected row. | Read the feature mutation and the matching version validation in the API handler. |

---

## 🧪 Testing & Verification

Use the [Admin verification guide](./VERIFICATION.md) for manual scenarios, expected outcomes, and a report template.

The E2E suite requires Microsoft Edge and starts a loopback backend fixture. [Playwright configuration](playwright.config.ts)

```powershell
npm run type-check   # TypeScript strict check (tsc --noEmit)
npm run lint         # ESLint (--max-warnings 0)
npm test             # 17 BFF, cookie, CSRF, refresh & RBAC unit tests
npm run test:e2e     # Playwright browser E2E (uses loopback fixture; no live DB/Gemini)
npm run build        # Production Next.js build verification
```

### Review a UI change

| Check | What to verify |
| :--- | :--- |
| Signed-out access | A direct link to a protected page returns to the login screen. |
| Account dialog | Opening, canceling and confirming use the intended test account. |
| Role and status labels | Text identifies the state even when a status color is hard to distinguish. |
| Tables on mobile | The action controls fit on a phone and still open the correct record. |
| Reload and logout | A valid session can be restored. Logging out clears access across tabs. |
| Data and fallback states | UI clearly identifies sample data and provider outages. |

### Troubleshooting

| Symptom | What to check |
| :--- | :--- |
| Login page opens but the request fails with `503` | Check backend health and verify `BACKEND_URL` points to the running instance. |
| Login returns a permission error | Confirm the account is an admin in the database connected to this backend. |
| A write request returns `403` after changing hosts | Check that `ADMIN_ORIGIN` matches the address bar's origin, including the port. Also check the account has the required permission. |
| Saving an account or place returns `409` | Refresh the current record and review its latest state before repeating the operation. |
| Browser tests time out during startup | Check that Edge is installed and that the fixture and test server ports, `19091` and `3101`, are free. |

### Read a failure code

| Code or response | Meaning in the console | What to check next |
| :--- | :--- | :--- |
| `AUTH_001` | The session has expired or is no longer available. | Return to login and check if you can establish a new session. |
| `AUTH_002` | The account lacks access to the requested page or action. | Check which account is signed in and which permission the action requires. |
| `ADMIN_001` | The account record changed before the current write completed. | Reload the record and inspect the current role and lock state. |
| `ADMIN_005` | The place record changed before the current write completed. | Reload the catalog and review the current record before editing again. |
| `CSRF` | The request origin did not pass validation. | Compare the browser origin with `ADMIN_ORIGIN` and reload the console. |
| HTTP `429` | The request exceeded the configured rate limit. | Wait before retrying and note which action triggered the limit. |
| `UPSTREAM` | The console could not complete the request to the backend. | Check the backend service, the configured origin and access to that service. |

> **Related Docs:** [MongoDB AI Telemetry](../../docs/MONGODB_AI_TELEMETRY.md) · [WeGo Main README](../../README.md)
