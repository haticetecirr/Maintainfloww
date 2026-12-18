# MaintainFlow

Equipment maintenance and work order management for a single factory or workshop.
Operators report faults, the maintenance supervisor prioritizes and assigns them,
technicians carry out the work, and every machine keeps a complete service history.

Requirements and design are described in the team's SRS (v1.0) and Software Design Document (v1.0).

| Part     | Technology                                   |
|----------|----------------------------------------------|
| Backend  | Java 17, Spring Boot 3.5, Spring Data JPA    |
| Frontend | React 19, Vite                               |
| Database | PostgreSQL 16                                |
| Run      | Docker Compose (one command, NFR-16)         |

## Quick start

Requirements: Docker Desktop (or Docker Engine with the Compose plugin).

```bash
cp .env.example .env          # optional: change passwords and the JWT secret
docker compose up --build
```

| Service  | Address                      |
|----------|------------------------------|
| Frontend | http://localhost:3000        |
| Backend  | http://localhost:8080/api    |
| Database | localhost:5432 (maintainflow / maintainflow) |

### Demo accounts

When the tables are empty, the backend creates 38 demo users and 45 demo machines
(turn off with `APP_SEED_ENABLED=false`). All demo accounts use the password **`Demo1234`**.

| Role                         | Usernames                  |
|------------------------------|----------------------------|
| Supervisor (Bakım sorumlusu) | `supervisor1`, `supervisor2` |
| Technician (Teknisyen)       | `tech1`–`tech3` mechanical, `tech4`–`tech6` electrical |
| Operator (Operatör)          | `operator1` … `operator30` |

## Running the tests

```bash
cd backend && mvn verify      # unit + integration tests (Docker must be running: PostgreSQL via Testcontainers)
cd frontend && npm test       # React component tests (Vitest + Testing Library)
```

## Configuration

| Variable               | Default                                   | Purpose |
|------------------------|-------------------------------------------|---------|
| `DB_URL`               | `jdbc:postgresql://localhost:5432/maintainflow` | Database connection |
| `DB_USERNAME`, `DB_PASSWORD` | `maintainflow`                      | Database user |
| `JWT_SECRET`           | development value                         | HS256 signing key, at least 32 characters. **Change it outside development.** |
| `APP_SEED_ENABLED`     | `true`                                    | Create demo users on an empty database |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000` | Frontend origins allowed during development |

## Local development (without Docker for the apps)

```bash
# 1. Database only
docker compose up -d db

# 2. Backend (Java 17+ and Maven 3.9+)
cd backend
mvn spring-boot:run

# 3. Frontend (Node.js 20.19+ or 22+)
cd frontend
npm install
npm run dev                   # http://localhost:5173, /api is proxied to :8080
```

## Repository layout

```
backend/    Spring Boot REST API (package com.maintainflow, feature-first packages)
frontend/   React single-page application
docs/       Test report and AI usage log
docker-compose.yml
```

## Team, modules and branches

Each member owns one module end to end (backend, frontend and tests) and commits
on their own branch with their own GitHub account. Changes reach `main` only through
pull requests. The branch names below are the agreed convention; each member creates
their own branch from `main`.

| # | Member  | Module                                         | Branch                                   |
|---|---------|------------------------------------------------|------------------------------------------|
| 1 | Hatice  | Users, login and infrastructure                | `feature/hatice-auth-infra`              |
| 2 | Azra    | Equipment management                           | `feature/azra-equipment`                 |
| 3 | Beliz   | Fault reporting, priority and assignment       | `feature/beliz-fault-reporting`          |
| 4 | İbrahim | Work order lifecycle and audit log             | `feature/ibrahim-workorder-lifecycle`    |
| 5 | Arda    | Planned maintenance, notifications, dashboard  | `feature/arda-pm-notifications-dashboard`|

### Git workflow

```bash
git fetch origin
git checkout -b feature/<your-branch> origin/main   # first time only
git merge origin/main         # later: get the latest shared code before you continue
# ... work, then commit with your own GitHub account
git push origin feature/<your-branch>
# open a pull request to main on GitHub
```

Module 1 provides the shared base (project skeleton, security, error handling and the
`User`, `Equipment` and `WorkOrder` entities). Merge `main` into your branch after
module 1's pull request is merged.

## Module 1 – Users, login and infrastructure (Hatice)

**Requirements:** UC-1, UC-2, FR-1, FR-2, FR-14 (technician list), NFR-1 to NFR-4, NFR-9, NFR-11, NFR-14, NFR-16.

### Backend

| Package | Classes | Purpose |
|---------|---------|---------|
| `config` | `SecurityConfig`, `WebConfig`, `DemoDataSeeder` | Security filter chain, BCrypt, CORS, demo users |
| `security` | `JwtService`, `JwtAuthFilter`, `CurrentUser`, `AuthenticatedUser`, `RestAuthErrorHandler` | JWT (HS256, 8 h), per-request user check, JSON 401/403 |
| `common` | `GlobalExceptionHandler`, `ErrorResponse`, `ErrorCode`, `exception/*` | One JSON error format for the whole API (SDD 2.7) |
| `auth` | `AuthController`, `AuthService`, `dto/*` | `POST /api/auth/login` |
| `user` | `User`, `Role`, `Specialty`, `UserRepository`, `UserService`, `UserController`, `dto/*` | User management |
| `equipment`, `workorder` | `Equipment`, `WorkOrder`, `FaultWorkOrder`, `PlannedWorkOrder`, `PartUsage`, `Comment`, enums, repositories | Shared entities used by modules 2–5 |

**Endpoints**

| Method and path | Roles | Purpose |
|-----------------|-------|---------|
| `POST /api/auth/login` | Public | Returns `{ token, expiresAt, user }` |
| `GET /api/users` | Supervisor | List all users |
| `POST /api/users` | Supervisor | Create a user (`username`, `password`, `fullName`, `role`, `specialty`) |
| `PUT /api/users/{uid}` | Supervisor | Edit name, role and specialty |
| `PATCH /api/users/{uid}/deactivate` | Supervisor | Deactivate (never delete) |
| `PUT /api/users/{uid}/password` | Supervisor | Set or reset a password (`newPassword`) |
| `GET /api/users/technicians` | Supervisor | Active technicians with specialty and open work order count |

**Rules**

- Passwords are stored only as BCrypt hashes and are never returned (NFR-1).
- Usernames are unique and case-insensitive (stored in lower case).
- Technicians must have a specialty; other roles never have one.
- A deactivated user cannot log in, and an existing token stops working at once,
  because `JwtAuthFilter` loads the user and checks the active flag on every request.
- A supervisor cannot deactivate their own account or change their own role.
- A technician with open work orders cannot be deactivated or moved to another role
  until the work is reassigned.
- Wrong username, wrong password and deactivated account all return the same 401 message.

**Error format** (every error of every module):

```json
{ "status": 400, "code": "VALIDATION_ERROR", "message": "One or more fields are invalid",
  "fieldErrors": [ { "field": "username", "code": "Duplicate", "message": "Username is already taken" } ] }
```

### Frontend

| Path | Purpose |
|------|---------|
| `src/api/client.js` | Axios instance: adds the JWT, sends the user to Login on 401 |
| `src/api/errors.js` | Turns error codes and field errors into Turkish texts |
| `src/auth/` | `AuthContext` (current user and role), `RequireAuth` route guard, session storage |
| `src/i18n/tr.js` | All Turkish texts and error messages (NFR-9) |
| `src/components/` | `Layout` with role-based menu (`menu.js`), `Modal`, `ConfirmDialog`, `Badge`, `FormField`, `Alert` |
| `src/pages/LoginPage.jsx` | Login screen |
| `src/pages/users/` | User management page with create/edit, password and deactivate dialogs |
| `src/utils/format.js` | `dd.MM.yyyy HH:mm` date formatting |

### How other modules use this module

- **Current user in a service:** inject `CurrentUser` and call `currentUser.get()` (entity) or
  `currentUser.id()`, `currentUser.hasRole(Role.TECHNICIAN)`.
- **Role check on an endpoint:** `@PreAuthorize("hasRole('SUPERVISOR')")` or
  `@PreAuthorize("hasAnyRole('TECHNICIAN','SUPERVISOR')")`.
- **Errors:** throw `NotFoundException`, `ValidationException`, `ForbiddenException`,
  `InvalidTransitionException`, `ConcurrentModificationException`, `PmConflictException` or
  `InvalidFileException`; `GlobalExceptionHandler` builds the response.
- **Integration tests:** extend `support/IntegrationTest`; use `createUser(Role.X)` and
  `bearer(user)` for the `Authorization` header.
- **Frontend:** call the API through `src/api/client.js`, show errors with `errorMessage(err)`,
  add new texts to `tr.js`, and replace your `ComingSoonPage` route in `App.jsx`.

## Module 2 – Equipment management (Azra)

**Requirements:** UC-3, UC-4, FR-3, FR-4, FR-5, FR-6, FR-22 (next date), FR-28, FR-31, NFR-3, NFR-10, NFR-11.

### Backend

| Package | Classes | Purpose |
|---------|---------|---------|
| `equipment` | `EquipmentController`, `EquipmentService`, `EquipmentSpecifications` | Register, search and filter, deactivate, detail page |
| `equipment` | `EquipmentStatusService`, `EquipmentStatusListener` | Automatic equipment status (FR-28) with the **Observer** pattern |
| `equipment` | `RepeatedFailureDetector`, `EquipmentWorkOrderRepository` | Repeated-failure rule (FR-31) and the work order queries of this module |
| `equipment/dto` | `EquipmentRequest`, `EquipmentResponse`, `EquipmentDetailResponse`, `WorkOrderHistoryItem` | API data |
| `workorder/event` | `WorkOrderEvent`, `WorkOrderEventType` | Shared event of the Observer pattern (SDD 5.2) |
| `config` | `EquipmentDemoDataSeeder` | 45 demo machines (12 CNC, 8 presses, 6 welding robots, 4 compressors, 10 conveyors, 5 auxiliary) |

**Endpoints**

| Method and path | Roles | Purpose |
|-----------------|-------|---------|
| `GET /api/equipment?q=&category=&status=&active=` | All | Search by code or name, filter by category, status and active flag (FR-6) |
| `GET /api/equipment/{eid}` | All | Detail: `{ equipment, openWorkOrders, history }` (FR-5) |
| `GET /api/equipment/repeated-failures` | All | Active equipment flagged as repeated-failure (FR-31), for the dashboard |
| `POST /api/equipment` | Supervisor | Create (FR-3) |
| `PUT /api/equipment/{eid}` | Supervisor | Edit (FR-3) |
| `PATCH /api/equipment/{eid}/deactivate` | Supervisor | Deactivate, never delete (FR-4) |

**Rules**

- Codes are unique and stored in upper case (`cnc-01` → `CNC-01`).
- If the next maintenance date is empty it is calculated: last maintenance + interval, or today + interval (FR-22).
  It must be after the last maintenance date, and the last date cannot be in the future.
- Equipment is never deleted (no DELETE endpoint). Deactivated equipment keeps its history and is hidden
  from `active=true` lists, which the fault form uses. Equipment with open work orders cannot be deactivated.
- The status is **not** part of any request; only the system sets it (FR-28):
  Out of Order if an active fault work order (not Closed or Rejected) has impact Slowed or Stopped;
  otherwise Under Maintenance if a planned work order is In Progress or On Hold; otherwise Running.
- Repeated failure (FR-31): 3 or more fault work orders in the last 90 days, or 2 or more for critical
  equipment. Rejected reports are not counted.
- The detail page lists open work orders (not Closed or Rejected) and the history of finished ones with
  findings, actions and parts used.

### Frontend

| Path | Purpose |
|------|---------|
| `src/api/equipment.js` | API calls of this module |
| `src/pages/equipment/EquipmentListPage.jsx` | List with search, category and status filters; supervisor can add, edit, deactivate and show inactive equipment |
| `src/pages/equipment/EquipmentFormDialog.jsx` | Create and edit form with client-side checks |
| `src/pages/equipment/EquipmentDetailPage.jsx` | Detail, open work orders and history (`/equipment/:id`) |
| `src/components/EquipmentStatusBadge.jsx` | Status with color and Turkish text (NFR-10) |

### How other modules use this module

- **Publish an event after every work order change** (modules 3, 4 and 5). The equipment status is then
  updated automatically in the same transaction; nothing else is needed:

  ```java
  events.publishEvent(new WorkOrderEvent(WorkOrderEventType.STATUS_CHANGED, wo, actor, oldStatus, wo.getStatus(), reason));
  events.publishEvent(WorkOrderEvent.of(WorkOrderEventType.CREATED, wo, actor));
  ```

  The audit log and notification listeners (modules 4 and 5) listen to the same `WorkOrderEvent`.
- **Load equipment by id:** `equipmentService.getById(id)` (404 if missing).
- **Fault form (module 3):** list choices with `GET /api/equipment?active=true`.
- **Dashboard (module 5):** `equipmentService.findRepeatedFailures()` or `GET /api/equipment/repeated-failures`;
  Out of Order count with `GET /api/equipment?status=OUT_OF_ORDER&active=true`.
