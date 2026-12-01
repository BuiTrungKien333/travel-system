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

---

## 🧪 Testing & Verification

The E2E suite requires Microsoft Edge and starts a loopback backend fixture. [Playwright configuration](playwright.config.ts)

```powershell
npm run type-check   # TypeScript strict check (tsc --noEmit)
npm run lint         # ESLint (--max-warnings 0)
npm test             # 17 BFF, cookie, CSRF, refresh & RBAC unit tests
npm run test:e2e     # Playwright browser E2E (uses loopback fixture; no live DB/Gemini)
npm run build        # Production Next.js build verification
```

> **Related Docs:** [MongoDB AI Telemetry](../../docs/MONGODB_AI_TELEMETRY.md) · [WeGo Main README](../../README.md)
