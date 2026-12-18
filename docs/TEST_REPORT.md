# MaintainFlow – Test Report

Test case IDs reuse the requirement ID (SRS 1.5): `TC-FR-2-3` is the third test of FR-2.
Type: **U** = unit test (JUnit 5 + Mockito), **I** = integration test (`@SpringBootTest` + MockMvc
against PostgreSQL in Docker via Testcontainers), **F** = frontend component test (Vitest + Testing Library).

How to run: `cd backend && mvn verify` and `cd frontend && npm test`.

Each member adds the rows of their own module.

## Module 1 – Users, login and infrastructure (Hatice)

Result of the last run: backend 50 tests, 0 failures; frontend 24 tests, 0 failures.

| Test case | Req. | Type | Scenario | Expected result | Result |
|-----------|------|------|----------|-----------------|--------|
| TC-FR-1-1 | FR-1 | I | Log in with correct username and password | 200, token and user data, no password hash | Pass |
| TC-FR-1-2 | FR-1 | I | Username typed in upper case | 200 (usernames are case-insensitive) | Pass |
| TC-FR-1-3 | FR-1 | I | Wrong password | 401 `UNAUTHORIZED`, no token | Pass |
| TC-FR-1-4 | FR-1 | I | Unknown username | 401 `UNAUTHORIZED` | Pass |
| TC-FR-1-5 | FR-1 | U | Username is stored trimmed and in lower case | `ayse.polat` | Pass |
| TC-FR-1-6 | FR-1 | U | AuthService with correct password | Token returned | Pass |
| TC-FR-1-7 | FR-1 | U | AuthService with wrong password | `UnauthorizedException`, no token generated | Pass |
| TC-FR-1-8 | FR-1 | U | Unknown user | Same message as wrong password | Pass |
| TC-FR-2-1 | FR-2 | I | Deactivated user logs in | 401 | Pass |
| TC-FR-2-2 | FR-2 | I | Deactivated user uses a token issued before deactivation | 401 | Pass |
| TC-FR-2-3 | FR-2 | I | Supervisor creates a technician | 201, role and specialty saved | Pass |
| TC-FR-2-4 | FR-2 | I | New user logs in | 200 | Pass |
| TC-FR-2-5 | FR-2 | I | Duplicate username | 400, field `username`, rule `Duplicate` | Pass |
| TC-FR-2-6 | FR-2 | I | Technician without specialty | 400, field `specialty` | Pass |
| TC-FR-2-7 | FR-2 | I | Supervisor edits name, role and specialty | 200 with new values | Pass |
| TC-FR-2-8 | FR-2 | I | Edit unknown user | 404 `NOT_FOUND` | Pass |
| TC-FR-2-9 | FR-2 | I | Deactivate user | 200, `active=false`, record still in database, login refused | Pass |
| TC-FR-2-10 | FR-2 | I | Supervisor deactivates own account | 400 | Pass |
| TC-FR-2-11 | FR-2 | I | Password reset | Old password 401, new password 200 | Pass |
| TC-FR-2-12 | FR-2 | U | Duplicate username in service | `ValidationException`, nothing saved | Pass |
| TC-FR-2-13 | FR-2 | U | Technician without specialty | `ValidationException` | Pass |
| TC-FR-2-14 | FR-2 | U | Operator created with a specialty | Specialty dropped | Pass |
| TC-FR-2-15 | FR-2 | U | Update name, role and specialty | New values | Pass |
| TC-FR-2-16 | FR-2 | U | Update unknown user | `NotFoundException` | Pass |
| TC-FR-2-17 | FR-2 | U | Supervisor changes own role | `ValidationException`, role unchanged | Pass |
| TC-FR-2-18 | FR-2 | U | Technician with open work orders moved to another role | `ValidationException` | Pass |
| TC-FR-2-19 | FR-2 | U | Deactivate | Inactive, `delete` never called | Pass |
| TC-FR-2-20 | FR-2 | U | Deactivate own account | `ValidationException` | Pass |
| TC-FR-2-21 | FR-2 | U | Deactivate technician with open work orders | `ValidationException`, still active | Pass |
| TC-FR-2-22 | FR-2 | U | Change password | New BCrypt hash matches | Pass |
| TC-FR-2-23 | FR-2 | U | Deactivated user logs in (service) | `UnauthorizedException` | Pass |
| TC-FR-14-1 | FR-14 | I | Technician list | Specialty shown; only Assigned/In Progress/On Hold counted | Pass |
| TC-FR-14-2 | FR-14 | U | Technician list in service | Open work order count from repository | Pass |
| TC-NFR-1-1 | NFR-1 | I | Password in database after create | BCrypt hash (`$2…`), not plain text | Pass |
| TC-NFR-1-2 | NFR-1 | U | Password passed to repository | Hash, matches with BCrypt | Pass |
| TC-NFR-2-1 | NFR-2 | I | Request without token | 401 `UNAUTHORIZED` | Pass |
| TC-NFR-2-2 | NFR-2 | I | Request with invalid token | 401 | Pass |
| TC-NFR-2-3 | NFR-2 | U | Token content and lifetime | User id inside, expires after 8 hours | Pass |
| TC-NFR-2-4 | NFR-2 | U | Expired token | Rejected | Pass |
| TC-NFR-2-5 | NFR-2 | U | Token signed with another key | Rejected | Pass |
| TC-NFR-2-6 | NFR-2 | U | Tampered or garbage token | Rejected | Pass |
| TC-NFR-2-7 | NFR-2 | U | JWT secret shorter than 32 characters | Application refuses to start | Pass |
| TC-NFR-3-1 | NFR-3 | I | Operator / technician call user endpoints | 403 `FORBIDDEN` | Pass |
| TC-NFR-4-1 | NFR-4 | I | Login with empty fields | 400 with 2 field errors | Pass |
| TC-NFR-4-2 | NFR-4 | I | Malformed JSON | 400 `VALIDATION_ERROR` | Pass |
| TC-NFR-4-3 | NFR-4 | I | Invalid username, short password, empty name | 400 with field errors for all three | Pass |
| TC-NFR-4-4 | NFR-4 | I | Unknown role value `ADMIN` | 400 `VALIDATION_ERROR` | Pass |
| TC-NFR-11-1 | NFR-11 | I | Deactivated user stays in database | Record present | Pass |
| TC-NFR-11-2 | NFR-11 | I | `DELETE /api/users/{id}` | 405, record present | Pass |
| — | FR-24, FR-28 | U | `WorkOrderTest`: new orders start Open; Closed/Rejected not active; overdue only while pending | As described | Pass |

**Frontend (F)**

| Test file | Scenarios | Result |
|-----------|-----------|--------|
| `LoginPage.test.jsx` | Successful login opens home page; wrong password shows Turkish error; button disabled while empty; anonymous user sent to login | Pass |
| `Layout.test.jsx` | Menu per role (supervisor, operator, technician); operator opening `/users` sees 403 page; logout clears the session | Pass |
| `UsersPage.test.jsx` | List with Turkish labels; search; no self-deactivation; create technician; client validation; duplicate username error from server; deactivate with confirmation; set password | Pass |
| `errors.test.js` | Error codes and field rules mapped to Turkish; network error | Pass |
| `session.test.js` | Session kept, expired session dropped, logout clears | Pass |

## Module 2 – Equipment management (Azra)

Result of the last run: backend 41 new tests (91 in total), 0 failures; frontend 17 new tests (41 in total), 0 failures.

| Test case | Req. | Type | Scenario | Expected result | Result |
|-----------|------|------|----------|-----------------|--------|
| TC-FR-3-1 | FR-3 | U | Create equipment with code `  cnc-01 ` | Code `CNC-01`, status Running, active | Pass |
| TC-FR-3-2 | FR-3 | U | Duplicate code | `ValidationException` on `code`, nothing saved | Pass |
| TC-FR-3-3 | FR-3 | U | Next maintenance date before last date | `ValidationException`, rule `BeforeLast` | Pass |
| TC-FR-3-4 | FR-3 | U | Last maintenance date in the future | `ValidationException` on `lastMaintenanceDate` | Pass |
| TC-FR-3-5 | FR-3 | U | Edit name, category, criticality, interval | New values; status unchanged | Pass |
| TC-FR-3-6 | FR-3 | U | Edit to the code of another equipment | `ValidationException` | Pass |
| TC-FR-3-7 | FR-3 | U | Edit unknown equipment | `NotFoundException` | Pass |
| TC-FR-3-8 | FR-3 | I | Supervisor creates equipment | 201, code in upper case, Running, active | Pass |
| TC-FR-3-9 | FR-3 | I | Duplicate code (different case) | 400, field `code`, rule `Duplicate` | Pass |
| TC-FR-3-10 | FR-3 | I | Supervisor edits equipment | 200 with new name | Pass |
| TC-FR-3-11 | FR-3 | I | Edit unknown equipment | 404 `NOT_FOUND` | Pass |
| TC-FR-4-1 | FR-4 | U | Deactivate | Inactive, `delete` never called | Pass |
| TC-FR-4-2 | FR-4 | U | Deactivate equipment with open work orders | `ValidationException`, still active | Pass |
| TC-FR-4-3 | FR-4 | I | Deactivate | 200, `active=false`, record in database, hidden from `active=true` list | Pass |
| TC-FR-4-4 | FR-4 | I | Deactivate equipment with an open fault | 400, rule `EquipmentOpenWorkOrders` | Pass |
| TC-FR-5-1 | FR-5 | U | Detail of unknown equipment | `NotFoundException` | Pass |
| TC-FR-5-2 | FR-5 | I | Operator, technician and supervisor open list and detail | 200 for all roles; 401 without token | Pass |
| TC-FR-5-3 | FR-5 | I | Detail with a closed fault (findings, actions, parts) and an open PM | PM in open work orders; fault in history with findings, technician and parts | Pass |
| TC-FR-5-4 | FR-5 | I | Detail of unknown equipment | 404 | Pass |
| TC-FR-6-1..4 | FR-6 | I | Search by name (case-insensitive) and code; filter by category and status; unknown category | Matching rows only; 400 for unknown value | Pass |
| TC-FR-22-1 | FR-22 | U | Next date empty, last date given | Next = last + interval | Pass |
| TC-FR-22-2 | FR-22 | U | Next and last date empty | Next = today + interval | Pass |
| TC-FR-22-3 | FR-22 | I | Create with last date 10 days ago, interval 60 | Next date = today + 50 days | Pass |
| TC-FR-28-1 | FR-28 | U | No work orders | Running | Pass |
| TC-FR-28-2 | FR-28 | U | Active fault (Open … Completed) with impact Stopped or Slowed | Out of Order | Pass |
| TC-FR-28-3 | FR-28 | U | Active fault without production impact | Running | Pass |
| TC-FR-28-4 | FR-28 | U | Only Closed or Rejected faults | Running | Pass |
| TC-FR-28-5 | FR-28 | U | PM In Progress or On Hold | Under Maintenance | Pass |
| TC-FR-28-6 | FR-28 | U | PM Open, Assigned or Completed | Running | Pass |
| TC-FR-28-7 | FR-28 | U | PM On Hold and urgent fault In Progress (FR-26) | Out of Order | Pass |
| TC-FR-28-8 | FR-28 | U | `recalculate` | Status stored on the equipment | Pass |
| TC-FR-28-9 | FR-28 | U | Edit equipment that is Out of Order | Status unchanged | Pass |
| TC-FR-28-10 | FR-28 | I | `PUT` with `"status": "OUT_OF_ORDER"` | Ignored, status stays Running | Pass |
| TC-FR-28-11 | FR-28 | I | Observer: fault (Stopped) created → completed → closed, `WorkOrderEvent` published each time | Out of Order → Out of Order → Running | Pass |
| TC-FR-28-12 | FR-28 | I | Observer: PM In Progress → On Hold → Completed | Under Maintenance → Under Maintenance → Running | Pass |
| TC-FR-31-1 | FR-31 | U | Normal equipment with 2 and 3 faults | Flagged from 3 | Pass |
| TC-FR-31-2 | FR-31 | U | Critical equipment with 1 and 2 faults | Flagged from 2 | Pass |
| TC-FR-31-3 | FR-31 | U | No faults | Not flagged | Pass |
| TC-FR-31-4 | FR-31 | U | Window start | 90 days before now | Pass |
| TC-FR-31-5 | FR-31 | U | Search with 2 faults on a normal and a critical machine | Only the critical one flagged | Pass |
| TC-FR-31-6 | FR-31 | I | Rejected fault and fault older than 90 days on the same machine | Not counted; critical machine with 2 faults listed in `/repeated-failures` | Pass |
| TC-NFR-3-2 | NFR-3 | I | Operator / technician create, edit or deactivate equipment | 403 `FORBIDDEN` | Pass |
| TC-NFR-3-3 | NFR-3 | I | All roles view equipment | 200 | Pass |
| TC-NFR-4-5 | NFR-4 | I | Invalid code, empty name, no category, interval 0 | 400 with field errors for all four | Pass |
| TC-NFR-11-3 | NFR-11 | U | Deactivate does not delete | `delete` never called | Pass |
| TC-NFR-11-4 | NFR-11 | I | Deactivated equipment stays in database | Record present | Pass |
| TC-NFR-11-5 | NFR-11 | I | `DELETE /api/equipment/{id}` | 405, record present | Pass |

**Frontend (F)**

| Test file | Scenarios | Result |
|-----------|-----------|--------|
| `EquipmentListPage.test.jsx` | Status, category, criticality, repeated-failure and overdue labels with text; only active equipment by default; search and filters sent to the server; operator sees no add/edit/deactivate; supervisor shows inactive; create with server-calculated next date; client validation; duplicate code error from server; deactivate with confirmation and open work order error | Pass |
| `EquipmentDetailPage.test.jsx` | Equipment data, status and repeated-failure warning; open work orders with status, priority and technician; history with findings and parts; edit only for supervisor; 404 message | Pass |
| `format.test.js` | `dd.MM.yyyy` without day shift, 24-hour time, overdue date check | Pass |
