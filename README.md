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
| `APP_SCHEDULER_ENABLED` | `true`                                   | Daily planned maintenance job (06:00 and at start-up, FR-23, FR-24) |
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

## Module 3 – Fault reporting, priority and assignment (Beliz)

**Requirements:** UC-5, UC-6, UC-7, UC-8, FR-7 to FR-16, FR-26, NFR-3, NFR-4, NFR-5, NFR-8, NFR-10, NFR-11, NFR-12.

### Backend

| Package | Classes | Purpose |
|---------|---------|---------|
| `workorder` | `WorkOrderController`, `WorkOrderService`, `WorkOrderSpecifications` | Report a fault, lists and detail, comments, assign, priority, reject |
| `workorder/priority` | `PriorityStrategy`, `ImpactBasedPriorityStrategy` | Priority suggestion and target date (FR-12, FR-13) with the **Strategy** pattern |
| `workorder/factory` | `WorkOrderFactory`, `FaultReportCommand` | Creates fault and planned work orders (FR-11, FR-23) with the **Factory** pattern |
| `workorder/state` | `WorkOrderState`, `AbstractWorkOrderState`, `OpenState` … `RejectedState`, `WorkOrderStateRegistry`, `TransitionContext` | Status rules with the **State** pattern: assign, reassign, reject, hold |
| `workorder/dto` | `FaultReportRequest`, `AssignRequest`, `PriorityChangeRequest`, `RejectRequest`, `CommentRequest`, `WorkOrderSummary`, `WorkOrderDetailResponse`, `CommentResponse`, `PmConflictDetails` | API data |
| `file` | `PhotoStorageService` | Photo upload: JPEG/PNG checked by content, max 5 MB, UUID file names (FR-8, NFR-5) |
| `config` | `FaultDemoDataSeeder` | 7 demo fault reports (5 Open, 2 Assigned) |

**Endpoints**

| Method and path | Roles | Purpose |
|-----------------|-------|---------|
| `POST /api/work-orders/faults` (multipart) | All | Report a fault: `equipmentId`, `title`, `description`, `impact`, `safetyRisk`, optional `photo` (FR-7, FR-8) |
| `GET /api/work-orders?equipmentId=&type=&status=&active=&mine=` | All | Lists: open faults on a machine (FR-9), my reports (`mine=true` for an operator, FR-10), review queue (`status=OPEN`), my work orders (`mine=true` for a technician). Several statuses: `status=ASSIGNED,IN_PROGRESS` |
| `GET /api/work-orders/{id}` | All | `{ workOrder, description, hasPhoto, suggestedPriority, comments, recentOnEquipment }` (last 4 on the machine, FR-19) |
| `GET /api/work-orders/{id}/photo` | All | The photo (only with a valid token) |
| `POST /api/work-orders/{id}/comments` | Operator (own report), Supervisor | Comment until Closed or Rejected (FR-10) |
| `POST /api/work-orders/{id}/assign` | Supervisor | `{ technicianId, reason, version, confirmPausePm }` assign or reassign (FR-14, FR-15, FR-26) |
| `PUT /api/work-orders/{id}/priority` | Supervisor | `{ priority, reason, version }` (FR-12, FR-15) |
| `POST /api/work-orders/{id}/reject` | Supervisor | `{ reason, version }` (FR-16) |

**Rules**

- A new report creates a fault work order with status **Open**; reporter and time are set by the system (FR-7, FR-11).
  Inactive equipment cannot get new reports.
- Suggested priority (FR-12): Production stopped or safety risk = Urgent; Slowed = High on critical equipment,
  Medium otherwise; No impact = Low. Target date = creation time + 1 / 3 / 7 / 14 days (FR-13).
  When the supervisor changes the priority, the target date is recalculated from the creation time.
- A reason is mandatory to reassign, to reject and to change the priority once a technician is assigned.
  During the first review of an Open report the supervisor may change the priority without a reason.
- Allowed transitions of this module (FR-17): Open → Assigned, Open → Rejected,
  Assigned / In Progress / On Hold → Assigned (other technician). Everything else returns
  `409 INVALID_TRANSITION` and nothing changes. Only active technicians can be assigned.
- **Urgent fault during planned maintenance (FR-26):** if the technician has a planned work order In Progress,
  the first assign call returns `409 PM_CONFLICT` with `details` (`workOrderId`, `equipmentCode`, `equipmentName`,
  `plannedDate`). After the supervisor confirms (`confirmPausePm: true`), the planned work order goes On Hold
  with the reason "Interrupted by urgent work order #id", gets the `interruptedBy` link, and the urgent work
  order is assigned, all in one transaction. Notes are kept.
- Every change sends the `version` the user saw; an old version returns `409 CONCURRENT_MODIFICATION` (NFR-12).
- Reports are never deleted (no DELETE endpoint); wrong or duplicate ones are rejected (FR-16, NFR-11).
- Photos: only JPEG or PNG, checked by the first bytes of the file, max 5 MB, stored as `<uuid>.jpg|png` in
  `PHOTO_DIR` (Docker volume `photos`; default `uploads/photos` for local runs).

**Events published (Observer)** – each one updates the equipment status at once (module 2):

| Action | Event | `oldValue` → `newValue` | `reason` |
|--------|-------|-------------------------|----------|
| Report a fault | `CREATED` | `null` → `OPEN` | – |
| First assignment | `ASSIGNED` | `null` → technician (`User`) | – |
| Reassign | `REASSIGNED` | previous technician (`User`) → new technician (`User`) | yes |
| Change priority | `PRIORITY_CHANGED` | old → new `Priority` | if given |
| Reject | `STATUS_CHANGED` | `OPEN` → `REJECTED` | yes |
| Planned work paused for an urgent fault | `STATUS_CHANGED` (on the planned work order) | `IN_PROGRESS` → `ON_HOLD` | yes |

### Frontend

| Path | Purpose |
|------|---------|
| `src/api/workOrders.js` | API calls of this module |
| `src/pages/faults/ReportFaultPage.jsx` | Report a fault (`/faults/new`, `?equipmentId=` preselects a machine): equipment search by code, open-fault warning (FR-9), impact, safety risk, photo |
| `src/pages/faults/MyReportsPage.jsx` | Operator: own reports and all open faults read-only (`/my-reports`) |
| `src/pages/faults/ReviewQueuePage.jsx` | Supervisor: new reports and active work orders (`/review`) |
| `src/pages/faults/AssignDialog.jsx`, `PriorityDialog.jsx`, `RejectDialog.jsx` | Supervisor actions, including the planned maintenance confirmation (FR-26) |
| `src/pages/faults/FaultDetailDialog.jsx`, `FaultTable.jsx` | Report detail with photo, comments and last work orders on the machine; shared list |
| `src/components/PriorityBadge.jsx`, `WorkOrderStatusBadge.jsx` | Priority and status with color and Turkish text; "Gecikmiş" in red (NFR-10) |

### How other modules use this module

- **Module 4 (work order lifecycle):** add the actions `start`, `resume`, `complete`, `close`, `sendBack` and `reopen`
  to `WorkOrderState` / `AbstractWorkOrderState` and override them in the state classes; `InProgressState.hold`
  already exists. Add the endpoints to `WorkOrderController` and the methods to `WorkOrderService`; the
  "my work orders" list is `GET /api/work-orders?mine=true` for a technician. The audit listener can store the
  `User` values of `ASSIGNED` / `REASSIGNED` events by their full name.
- **Module 5 (planned maintenance):** create planned work orders with `workOrderFactory.createPlannedWorkOrder(equipment, date)`.
  The notification listener finds the technicians of `ASSIGNED` and `REASSIGNED` events in `oldValue` / `newValue`.

## Module 4 – Work order lifecycle and audit log (İbrahim)

**Requirements:** UC-9, UC-10, UC-15, FR-17, FR-18, FR-19, FR-20, FR-21, FR-32, FR-33, NFR-3, NFR-4, NFR-7, NFR-10, NFR-12.

### Backend

| Package | Classes | Purpose |
|---------|---------|---------|
| `workorder/state` | `WorkOrderState`, `AbstractWorkOrderState`, `AssignedState`, `InProgressState`, `OnHoldState`, `CompletedState`, `ClosedState`, `TransitionContext` | The lifecycle actions of the **State** pattern: start, hold, resume, complete, close, send back, reopen |
| `workorder` | `WorkOrderService.changeStatus`, `WorkOrderService.saveWorkRecord`, `WorkOrder.requireCompletionFields`, `WorkOrder.updateWorkRecord` | One method for all lifecycle actions; the work record and the completion rule (FR-21) |
| `workorder/dto` | `StatusChangeRequest`, `WorkRecordRequest`, `PartRequest`, `WorkRecordResponse` | API data; the work order detail now also has `workRecord` |
| `audit` | `AuditLog`, `AuditLogRepository`, `AuditLogListener`, `AuditLogService`, `AuditLogController`, `dto/AuditLogResponse` | Append-only audit log written by an **Observer** (FR-32, FR-33) |
| `config` | `LifecycleDemoDataSeeder` | 5 demo work orders: In Progress, On Hold, Completed, Closed and a reopened one, with their history |

**Endpoints**

| Method and path | Roles | Purpose |
|-----------------|-------|---------|
| `POST /api/work-orders/{id}/start` | Technician (assigned) | Assigned → In Progress, one tap |
| `POST /api/work-orders/{id}/hold` | Technician (assigned), Supervisor | In Progress → On Hold, reason required |
| `POST /api/work-orders/{id}/resume` | Technician (assigned) | On Hold → In Progress |
| `POST /api/work-orders/{id}/complete` | Technician (assigned) | In Progress → Completed when the work record is complete (FR-21) |
| `POST /api/work-orders/{id}/close` | Supervisor | Completed → Closed after checking the work |
| `POST /api/work-orders/{id}/send-back` | Supervisor | Completed → In Progress, reason required (problem continues) |
| `POST /api/work-orders/{id}/reopen` | Supervisor | Closed → Assigned to the same technician, reason required (FR-18) |
| `PUT /api/work-orders/{id}/work-record` | Technician (assigned) | `{ findings, actionsTaken, completionNote, noPartsUsed, parts: [{ name, code, quantity, unit }], version }` (FR-20) |
| `GET /api/work-orders/{id}/history` | All | Audit history, oldest first: `{ action, timestamp, userName, userRole, oldValue, newValue, reason }` (FR-32) |

Every lifecycle action has the body `{ reason, version }`; `reason` is only needed for hold, send back and reopen.
The technician's own list is `GET /api/work-orders?mine=true&status=ASSIGNED,IN_PROGRESS,ON_HOLD`, sorted by
priority and target date (FR-19).

**Rules**

- The full FR-17 table is now implemented in the state classes. Each action is allowed only in one status and
  only for the right person; anything else returns `409 INVALID_TRANSITION` (wrong status) or `403 FORBIDDEN`
  (wrong person) and nothing changes.
- Start, resume, complete and the work record: only the technician the work order is assigned to.
  Close, send back and reopen: only a supervisor. Hold: the assigned technician or a supervisor.
- The work record can be saved at any time before completion (Assigned, In Progress, On Hold), as a draft.
  Listing parts and selecting "No parts used" together is refused (`PartsConflict`).
- Complete (FR-21): findings, actions taken and completion note must be filled, and at least one part is listed or
  "No parts used" is selected (`PartsRequired`). Each part needs a name, a quantity greater than 0 and a unit.
- Send back keeps the work record so the technician can continue it. Reopen returns the work order to the same
  technician as Assigned, increases `reopenCount`, keeps the earlier work record and gives a new target date from
  the priority, counted from the reopen time.
- Equipment status (module 2) is updated after every action: a fault with impact Slowed or Stopped keeps the machine
  Out of Order until it is **closed**; a reopened one makes it Out of Order again (FR-28).
- **Audit log (FR-32):** `AuditLogListener` listens to every `WorkOrderEvent` (except `TARGET_DATE_PASSED`) and
  writes one row: user, time, action, old value, new value, reason. Statuses and priorities are stored by name
  (`IN_PROGRESS`), technicians by full name. It runs in the same transaction, so a change is never saved without
  its audit record.
- **Append-only (FR-33):** `AuditLog` has no setters and is `@Immutable`; `AuditLogRepository` extends Spring Data's
  empty `Repository` and offers only `save` and two read methods; the API has only `GET` for the history
  (PUT, POST and DELETE return 405).

**Events published (Observer)**

| Action | Event | `oldValue` → `newValue` | `reason` |
|--------|-------|-------------------------|----------|
| Start, hold, resume, complete, close, send back | `STATUS_CHANGED` | old → new `WorkOrderStatus` | hold and send back |
| Reopen | `REOPENED` | `CLOSED` → `ASSIGNED` | yes |

### Frontend

| Path | Purpose |
|------|---------|
| `src/api/workOrders.js` | `changeStatus`, `saveWorkRecord`, `getHistory` added |
| `src/pages/workorders/MyWorkOrdersPage.jsx` | Technician: own active and finished work orders (`/my-work-orders`, FR-19) |
| `src/pages/workorders/WorkOrdersPage.jsx` | Supervisor: work orders waiting for a check, active and closed (`/work-orders`) |
| `src/pages/workorders/WorkOrderDetailPage.jsx` | Work order page for every role (`/work-orders/:id`): details, photo, large action buttons for the user's role, work record, status history, last work orders on the machine |
| `src/pages/workorders/WorkRecordForm.jsx`, `WorkRecordView.jsx` | Findings, actions, parts table, "No parts used", completion note; draft save and complete |
| `src/pages/workorders/AuditHistory.jsx`, `ReasonDialog.jsx` | Status history as a timeline; reason dialog for hold, send back and reopen |
| `src/pages/workorders/workOrderUtils.js` | Which buttons a user sees, client-side FR-21 check, request body |
| `src/pages/faults/FaultDetailDialog.jsx` | New link "İş emri sayfası ve geçmiş" to the work order page |

### How other modules use this module

- **Module 5 (notifications):** the `NotificationListener` finds completed work orders in `STATUS_CHANGED` events with
  `newValue == COMPLETED` (notify supervisors), closed ones with `newValue == CLOSED` (notify the reporting operator)
  and reopened ones in `REOPENED` events (notify the assigned technician).
- **Module 5 (planned maintenance, FR-25):** when a `PlannedWorkOrder` reaches `COMPLETED`, update the equipment's
  last and next maintenance dates in a listener for the same event; no change to this module is needed.
- **Module 5 (dashboard, FR-30):** reopened work orders have `reopenCount > 0`; On Hold work orders are
  `GET /api/work-orders?status=ON_HOLD`.
- `PLANNED_DATE_CHANGED` events (FR-27) are written to the audit log automatically.

## Module 5 – Planned maintenance, notifications and dashboard (Arda)

**Requirements:** UC-11, UC-12 (postponed list), UC-13, UC-14, FR-22 to FR-25, FR-27, FR-29, FR-30, NFR-3, NFR-9, NFR-10, NFR-12.

### Backend

| Package | Classes | Purpose |
|---------|---------|---------|
| `maintenance` | `PlannedMaintenanceScheduler`, `PlannedMaintenanceService`, `PlannedMaintenanceRepository` | Daily job: planned work orders 7 days ahead (FR-23) and "target date passed" once (FR-24); postponed list and new planned date (FR-27) |
| `maintenance` | `PlannedMaintenanceListener` | **Observer**: a completed planned work order updates the equipment's last and next maintenance dates (FR-22, FR-25) |
| `maintenance` | `PlannedMaintenanceController`, `dto/PostponedMaintenanceItem`, `dto/PlannedDateRequest` | `GET /api/work-orders/postponed`, `PUT /api/work-orders/{id}/planned-date` |
| `notification` | `Notification`, `NotificationType`, `NotificationRepository`, `NotificationListener`, `NotificationService`, `NotificationController`, `dto/NotificationResponse` | In-app notifications (FR-29); the listener is an **Observer** of `WorkOrderEvent` |
| `dashboard` | `DashboardService`, `DashboardRepository`, `DashboardController`, `dto/*` | All figures of FR-30 with count and list queries |
| `config` | `SchedulingConfig`, `MaintenanceDemoDataSeeder` | `@EnableScheduling`; 4 demo planned work orders (interrupted, overdue, in progress, completed) |

**Endpoints**

| Method and path | Roles | Purpose |
|-----------------|-------|---------|
| `GET /api/work-orders/postponed` | All | Planned work orders On Hold or past their planned date and not completed: `{ workOrder, originalPlannedDate, plannedDate, daysLate, interruptedById, interruptedByTitle }` (FR-26, FR-27) |
| `PUT /api/work-orders/{id}/planned-date` | Supervisor | `{ plannedDate, reason, version }` new date, today or later (FR-27) |
| `GET /api/notifications` | All (own only) | The newest 50 notifications of the logged-in user |
| `GET /api/notifications/unread-count` | All (own only) | `{ count }`, polled every 30 seconds by the menu |
| `POST /api/notifications/{nid}/read` | All (own only) | Mark one as read; someone else's notification returns 404 |
| `POST /api/notifications/read-all` | All (own only) | Mark all as read |
| `GET /api/dashboard` | All | `{ openWorkOrders, overdueWorkOrders, outOfOrderEquipment, repeatedFailures, plannedDueNext7Days, overduePlanned, reopened, onHold, technicianWorkload, generatedAt }` (FR-30, FR-31) |

New planned work orders are listed with `GET /api/work-orders?type=PLANNED&status=OPEN` and assigned with the
existing `POST /api/work-orders/{id}/assign` (module 3).

**Rules**

- **Daily job (FR-23, SDD 6.2):** every day at 06:00 and once at start-up. For each active equipment whose next
  maintenance date is at most 7 days away and that has no active planned work order, it creates one through
  `WorkOrderFactory.createPlannedWorkOrder` (status Open, priority Medium, target date = planned date 23:59) and
  publishes `CREATED` with no actor (the system). Supervisors get a reminder and assign it. A second run creates nothing new.
- **Overdue (FR-24):** `notifyOverdue` publishes `TARGET_DATE_PASSED` once for each pending work order (fault or
  planned) whose target date has passed and sets `overdueNotified`. "Overdue" is not a status; lists and the
  dashboard show it in red with the text "Gecikmiş".
- **Maintenance dates (FR-22, FR-25):** when a planned work order reaches Completed, last maintenance date =
  completion date and next = completion date + interval. Module 4 is not changed: the listener reacts to the
  `STATUS_CHANGED` event.
- **Postponed maintenance (FR-27):** On Hold (for example interrupted by an urgent fault, FR-26) or past the
  planned date, until completed. The supervisor sets a new date (today or later, not the same date); the original
  date is kept, the target date moves, the overdue flag is reset and `PLANNED_DATE_CHANGED` is written to the audit
  log. Wrong date `400` (`PastDate`, `SameDate`, `NotPlanned`), completed or closed work order `409`, old version
  `409 CONCURRENT_MODIFICATION`.
- **Notifications (FR-29):** `NotificationListener` follows the SRS table:

  | Event | Notified | Type |
  |-------|----------|------|
  | New fault reported (Urgent highlighted) | Supervisors | `NEW_FAULT` |
  | Planned work order created by the daily job | Supervisors | `PM_CREATED` |
  | Assigned | That technician | `ASSIGNED` |
  | Reassigned | Previous technician / new technician | `UNASSIGNED` / `ASSIGNED` |
  | Priority changed | Assigned technician | `PRIORITY_CHANGED` |
  | Completed | Supervisors | `COMPLETED` |
  | Closed or rejected | Reporting operator | `CLOSED` / `REJECTED` |
  | Reopened | Assigned technician | `REOPENED` |
  | Target date passed | Assigned technician and supervisors | `TARGET_DATE_PASSED` |

  Nobody is notified about their own action and inactive users get nothing, so technicians only hear about their
  own work orders. Notifications are never deleted (no DELETE endpoint); every query is filtered by the logged-in
  user. The API also stores a short English `message`; the screen shows the Turkish text of the `type`.
- **Dashboard (FR-30):** open = Open, Assigned, In Progress or On Hold; overdue = open with a passed target date;
  Out of Order equipment (FR-28); repeated failures from module 2 (FR-31); planned work orders due today to 7 days
  ahead; overdue planned work orders; reopened work orders not closed again; On Hold work orders; open work orders
  (Assigned, In Progress, On Hold) per active technician, including technicians with none.

### Frontend

| Path | Purpose |
|------|---------|
| `src/api/dashboard.js`, `src/api/notifications.js`, `src/api/maintenance.js` | API calls of this module |
| `src/pages/dashboard/Dashboard.jsx` | Shared dashboard on the home page: figure tiles (red when attention is needed), lists with links, technician workload |
| `src/pages/HomePage.jsx` | Shows the dashboard under the shortcuts |
| `src/pages/notifications/NotificationsPage.jsx` | Own notifications (`/notifications`): unread bold, Urgent in red; opening one marks it read and shows the work order; "Tümünü okundu say" |
| `src/components/NotificationBell.jsx` | Bell with the unread count in the top bar, refreshed every 30 seconds |
| `src/pages/maintenance/PlannedMaintenancePage.jsx` | `/postponed`: "Ertelenen bakımlar" with original and new date, delay and the urgent work order; "Atama bekleyenler" (supervisor assigns); "Tüm planlı bakımlar" |
| `src/pages/maintenance/PlannedDateDialog.jsx`, `maintenanceUtils.js` | New planned date with client-side checks |

### Demo data

At start-up `MaintenanceDemoDataSeeder` adds PRS-05 (planned maintenance In Progress, interrupted by the urgent
fault "Hidrolik hortum patladı" on PRS-06, so On Hold and postponed), KRB-05 (assigned, 3 days late, red),
KMP-04 (In Progress, the compressor shows "Bakımda") and KNV-06 (completed, maintenance dates updated). The daily
job then creates the Open planned work orders of the machines due within 7 days (for example CNC-08 and KRB-01).
