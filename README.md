# GoalPilot — Goal Management Portal

A full-lifecycle goal management platform — creation, manager approval, quarterly
check-ins, achievement scoring, and analytics reporting — with three role-based
portals (Employee, Manager, Admin). A Spring Boot API owns authentication and
authorization, backed by PostgreSQL.

> This README doubles as the project spec — feature checklists below map to the original BRD.

**[Live Demo](https://goalpilot-two.vercel.app/)**

Demo accounts (seeded fake data only — no real organization or personal data behind
any of them):

| Email | Password | Role |
|---|---|---|
| admin@demo.com | Admin@123 | admin |
| manager1@demo.com | Manager@123 | manager |
| emp1@demo.com | Employee@123 | employee |

## Highlights

- **Email/password auth with server-side authorization** — BCrypt hashes, HS256 JWTs,
  and an admin-owned org hierarchy (manager relationships are edited in the admin UI)
- **Microsoft Teams integration** — adaptive cards fire on goal submission, approval,
  return, and escalation via Power Automate webhooks (current-standard webhooks, not
  the deprecated connector path)
- **Rule-based escalation engine** — configurable thresholds, a 3-level escalation
  chain, admin-managed rules, with a scan-and-log audit trail
- **Spring Boot backend** — one authorization service (`SecurityService`) owns every
  "can this actor touch this entity?" rule: self / manager-of-employee / admin, the
  approval gate, locked-sheet immutability, and the role-change guard
- **Full analytics suite** — QoQ trend lines, completion heatmap, goal distribution,
  manager-effectiveness charts, all in Recharts
- **$0 infrastructure** — Vercel frontend plus any small JVM host

## Architecture

![Architecture Diagram](docs/architecture.drawio.png)

Source: `docs/architecture.drawio` — open in draw.io to edit or export.

### Data flow

| Action | Flow |
|---|---|
| Goal create | Employee → GoalForm (zod) → `POST /api/goals` → server checks sheet edit rights |
| Goal approve | Manager → ApprovalCard → `POST /api/goal-sheets/{id}/approve` → server verifies manager/admin, locks sheet, writes audit |
| Achievement | Employee → AchievementRow → `PUT /api/achievements/...` → server syncs shared-goal siblings |
| Check-in | Manager → CheckinModal → `POST /api/achievements/{id}/comments` |
| Escalation | Admin → `POST /api/escalation/scan` → server evaluates rules and upserts `escalation_log` |
| Export | Admin → Reports → `exportToXlsx` / `exportToCsv` → browser download |
| Teams notify | Any workflow event → Power Automate webhook → adaptive card in Teams channel |

## Key design decisions

**Authorization in one service, not scattered through controllers.** Every rule that
used to be a Postgres RLS policy now lives in `SecurityService`: employee self-access,
manager-of-employee, admin-only, the approval gate, locked-sheet immutability, and the
role/manager_id guard. Controllers stay thin and every rule is testable in isolation.

**Data-integrity rules are split between layers, and only one is enforced in the
database.** Shared-goal achievement propagation is server-side logic; weightage totals
(100%, max 8 goals) and quarter-window gating are checked in the API when a sheet is
submitted/approved, not by table constraints. Direct SQL writes could bypass them —
see Known limitations.

**Zustand for local UI state, React Query for server state — kept deliberately
separate.** Mixing them tends to produce components that don't know whether a piece
of state is a cache of the server or the actual source of truth. Keeping the
boundary explicit avoids that class of bug.

**Roles are data, and only admins can change them.** `profiles.role` and
`profiles.manager_id` are ordinary columns, but every write path to them is gated in
`SecurityService`. `supabase/schema.sql` is kept only as the legacy Supabase schema
(RLS + triggers) and is explicitly not applied to the API's database — `SecurityService`
is the single source of truth for authorization.

## What it does

Full goal lifecycle (weightage-validated sheets, submission gating, inline approval
editing, admin shared-goal push) · quarterly achievement tracking with live score
computation and manager check-in comments · reporting (department/quarter filters,
XLSX/CSV export, audit log with a red-strikethrough/green-diff view) · admin tooling
(cycle management, org-hierarchy editing, goal unlocking, escalation rules) ·
responsive layout with a mobile bottom-sheet drawer, skeleton loaders, and empty
states throughout.

## Demo walkthrough

1. Log in as employee — dashboard shows goal status, current quarter window,
   progress scores
2. Log in as manager — approval queue, inline weightage editing, team check-ins
3. Log in as admin — org stats, analytics (QoQ trends, heatmap, distribution,
   manager effectiveness), reports with XLSX/CSV export
4. Audit log — red-strikethrough/green-diff view with names resolved
5. Escalation rules — configure a threshold, run a scan, check the log
6. Teams notifications — trigger any workflow event, watch the adaptive card land
   in the corresponding channel
7. Escalation rules — configure a threshold, run a scan, inspect and resolve the log

## Tech stack

| Layer | Technology | Why / notes |
|---|---|---|
| Frontend | React 19 + Vite + TypeScript | route-level code splitting with `React.lazy` |
| Styling | Tailwind CSS v4 + shadcn/ui | utility-first, accessible component primitives |
| State | Zustand + React Query | local UI state vs. server state kept separate by design |
| Backend | Spring Boot 4 (Java 27) | REST API; JWT auth; Flyway-owned schema |
| Database | PostgreSQL 16 | constraints, FKs and native enums |
| Auth | Email + password, BCrypt, HS256 JWT | 8-hour tokens |
| Notifications | Microsoft Teams (Power Automate webhooks) | client-triggered — see Known limitations |
| Charts | Recharts | QoQ trend, distribution and manager-effectiveness charts |
| Heatmap | plain HTML table | the completion heatmap is hand-rolled, not Recharts |
| Forms | react-hook-form + zod | type-safe form validation |
| Export | SheetJS (xlsx) | XLSX + CSV export in-browser |
| Hosting | Vercel (frontend) + any JVM host (API) | managed Postgres or self-hosted |

## Setup

### Prerequisites
- Node.js 20+
- JDK 27 and Maven
- PostgreSQL 16 (local Docker container or a managed instance)
- (Optional) Power Automate webhooks for Teams notifications

### 1. Database

```bash
docker run -d --name goalpilot-pg -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=goalpilot -p 55432:5432 postgres:16-alpine
```

Flyway creates the schema automatically on first boot (`backend/src/main/resources/db/migration`).

### 2. Backend

```bash
cd backend
DB_URL=jdbc:postgresql://localhost:55432/goalpilot \
DB_USER=postgres DB_PASSWORD=postgres \
mvn spring-boot:run          # http://localhost:8090
```

Optional environment variables: `GOP_JWT_SECRET` (≥32 chars, replace the dev default),
`PORT`, `GOP_CORS_ORIGINS`.

Then load the demo data (creates the accounts in the table above):

```bash
psql -h localhost -p 55432 -U postgres -d goalpilot -f backend/src/main/resources/db/seed.sql
```

### 3. Frontend

```bash
npm ci
cp .env.local.example .env.local
# VITE_API_URL must point at the API (default http://localhost:8090)
npm run dev        # local dev
npm run build      # production build
```

### 4. Deploy

Deploy the frontend to Vercel and the API to any JVM host, pointing `VITE_API_URL` at
the API origin and `GOP_CORS_ORIGINS` at the frontend origin.

## Project structure

```
src/
├── components/
│   ├── ui/              # shadcn/ui primitives
│   ├── layout/          # AppShell, Sidebar, TopBar
│   ├── goals/           # GoalForm, GoalSheet, GoalApprovalCard
│   ├── checkins/        # AchievementRow, CheckinModal, ScoreBadge
│   └── analytics/       # AnalyticsCharts
├── pages/
│   ├── auth/            # Login, Callback
│   ├── employee/        # MyGoals, MyAchievements
│   ├── manager/         # TeamDashboard, ApprovalQueue, CheckinView
│   └── admin/           # CycleManager, OrgManager, Reports, AuditLog,
│                         # Analytics, EscalationRules, EscalationLog, ...
├── lib/                 # api client, typed endpoints, scoring, validation
└── store/               # authStore (Zustand)

backend/                 # Spring Boot API
├── src/main/java/com/goalpilot/
│   ├── security/        # JWT filter, SecurityService (all authorization rules)
│   ├── service/         # workflow, dashboard, analytics, escalation, reports
│   └── web/             # thin controllers + DTOs
└── src/main/resources/db/migration/   # Flyway schema

supabase/                # LEGACY Supabase schema (not applied; see its header)
docs/screenshots/        # UI captures used by the Screenshots section
```

## Known limitations

> These are deliberate trade-offs for a demo project, stated plainly rather than hidden.

- **Teams notifications are client-triggered and the webhook URLs are public.** The
  Power Automate webhook URLs use the `VITE_` prefix, so Vite inlines them into the
  JavaScript bundle. Anyone who loads the deployed site can extract them and post
  arbitrary cards to those Teams channels. Treat Teams notifications here as an
  illustrative integration; a production version needs a server-side sender that holds
  the webhook secret and a backend-side event trigger.
- **Weightage totals and quarter-window gating are application checks, not database
  constraints.** The schema enforces per-row weightage bounds (0–100) and foreign keys,
  but "goals total 100%" and "check-ins only inside the open quarter" are validated in
  the API. Direct SQL access to the database can bypass them.
- **Microsoft (Entra ID) sign-in is not implemented.** The `/auth/callback` route exists
  and says so; it does not complete an OAuth flow. Use the email/password accounts.
- **JWTs are stateless for 8 hours** with no revocation list, so signing out discards the
  token client-side rather than invalidating it server-side.
- **The escalation scan is manual.** An admin runs it from the UI; there is no scheduler.
- **The audit log records goal and goal-sheet changes only**, not every table mutation.

## Screenshots

| Employee dashboard | Manager approval queue | Admin analytics |
|---|---|---|
| ![Employee dashboard](docs/screenshots/employee-dashboard.png) | ![Manager approval queue](docs/screenshots/manager-approval-queue.png) | ![Admin analytics](docs/screenshots/admin-analytics.png) |
