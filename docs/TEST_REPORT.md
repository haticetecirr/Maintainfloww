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

## Module 3 – Fault reporting, priority and assignment (Beliz)

Result of the last run: backend 66 new tests (157 in total), 0 failures; frontend 20 new tests (61 in total), 0 failures.

| Test case | Req. | Type | Scenario | Expected result | Result |
|-----------|------|------|----------|-----------------|--------|
| TC-FR-4-5 | FR-4 | U | Report on inactive equipment | `ValidationException`, rule `InactiveEquipment`, nothing saved | Pass |
| TC-FR-4-6 | FR-4 | I | Report on inactive equipment | 400, rule `InactiveEquipment` | Pass |
| TC-FR-7-1 | FR-7 | U | Factory builds a fault work order | Title and description trimmed, reporter and creation time set | Pass |
| TC-FR-7-2 | FR-7 | U | Service records the reporter | Reporter = current user, `CREATED` event published | Pass |
| TC-FR-7-3 | FR-7 | I | Operator reports a fault | 201, status Open, reporter id, report time = now | Pass |
| TC-FR-8-1 | FR-8 | U | Store JPEG and PNG | Saved as `<uuid>.jpg` / `<uuid>.png`, original name not used | Pass |
| TC-FR-8-2 | FR-8 | I | Report with a photo, then load it | `hasPhoto=true`; photo returned as `image/jpeg`; 401 without token | Pass |
| TC-FR-8-3 | FR-8 | I | Report without a photo | 201, `hasPhoto=false`, photo endpoint 404 | Pass |
| TC-FR-9-1 | FR-9 | I | Open faults of one machine (`equipmentId`, `type=FAULT`, `active=true`) | Only the open fault; rejected one not listed | Pass |
| TC-FR-10-1 | FR-10 | I | Operator lists own reports (`mine=true`) | Only own reports, newest first, with status, priority, target date | Pass |
| TC-FR-10-2 | FR-10 | I | Operator lists all open faults | Other operators' reports included | Pass |
| TC-FR-10-3 | FR-10 | U | Other operator or technician comments | `ForbiddenException` | Pass |
| TC-FR-10-4 | FR-10 | U | Reporter comments; comment on a closed report | Saved, trimmed; closed report refused | Pass |
| TC-FR-10-5 | FR-10 | I | Comments of reporter, supervisor, other operator, technician, empty text | 201, 201, 403, 403, 400; detail shows 2 comments | Pass |
| TC-FR-11-1 | FR-11 | U | Factory output | Status Open, priority and target date set | Pass |
| TC-FR-11-2 | FR-11 | U | Service creates the work order | Status Open | Pass |
| TC-FR-11-3 | FR-11 | I | New report through the API | Type FAULT, status Open | Pass |
| TC-FR-11-4 | FR-11 | I | Review queue (`status=OPEN`, `type=FAULT`) | New report listed | Pass |
| TC-FR-12-1..5 | FR-12 | U | Table: Stopped, safety risk, Slowed on critical, Slowed on normal, No impact | Urgent, Urgent, High, Medium, Low | Pass |
| TC-FR-12-6 | FR-12 | U | Supervisor changes the priority of an Open report without reason | Accepted, `PRIORITY_CHANGED` event with old value | Pass |
| TC-FR-12-7 | FR-12 | I | Slowed on critical equipment | Priority High; detail `suggestedPriority` High | Pass |
| TC-FR-12-8 | FR-12 | I | Supervisor changes Low to Urgent | 200, priority Urgent | Pass |
| TC-FR-13-1 | FR-13 | U | Target dates | +1 / +3 / +7 / +14 days from creation | Pass |
| TC-FR-13-2 | FR-13 | U | Priority changed to Low | Target = creation + 14 days; overdue flag reset | Pass |
| TC-FR-13-3 | FR-13 | I | Priority changed to Urgent | Target = creation + 1 day in the database | Pass |
| TC-FR-14-3 | FR-14 | U | Open → Assigned with a technician | Assigned, technician set; without technician refused | Pass |
| TC-FR-14-4 | FR-14 | U | Assign publishes an event (for the audit log, FR-32) | `ASSIGNED`, new value = technician | Pass |
| TC-FR-14-5 | FR-14 | U | Assign an operator as technician | `ValidationException`, rule `NotTechnician` | Pass |
| TC-FR-14-6 | FR-14 | I | Supervisor assigns | 200, Assigned; technician's open count 1; listed in technician's `mine=true` | Pass |
| TC-FR-15-1 | FR-15 | U | Reassign from Assigned, In Progress, On Hold | Back to Assigned with the new technician | Pass |
| TC-FR-15-2 | FR-15 | U | Reassign without reason | `ValidationException` on `reason`, nothing changes | Pass |
| TC-FR-15-3 | FR-15 | U | Reassign event | `REASSIGNED` with previous and new technician and the reason | Pass |
| TC-FR-15-4 | FR-15 | U | Priority change on an Assigned work order without reason | `ValidationException` on `reason` | Pass |
| TC-FR-15-5 | FR-15 | I | Reassign with empty and with real reason | 400, then 200 with the new technician | Pass |
| TC-FR-16-1, 2 | FR-16 | U | Reject Open without and with a reason | Refused; then Rejected | Pass |
| TC-FR-16-3 | FR-16 | U | Reject from any other status | `InvalidTransitionException`, status unchanged | Pass |
| TC-FR-16-4 | FR-16 | U | Reject event | `STATUS_CHANGED` Open → Rejected with the reason | Pass |
| TC-FR-16-5 | FR-16 | I | Reject with empty and real reason; `DELETE` | 400, 200 Rejected; DELETE refused, record still in database | Pass |
| TC-FR-17-1 | FR-17 | U | Assign on Completed, Closed, Rejected; hold outside In Progress; Rejected is final | `InvalidTransitionException`, nothing changes | Pass |
| TC-FR-17-2 | FR-17 | I | Reject an Assigned work order; assign a Rejected one | 409 `INVALID_TRANSITION`, status unchanged | Pass |
| TC-FR-19-1 | FR-19 | I | Detail of a work order on a machine with 7 work orders | `recentOnEquipment` has the 4 newest others | Pass |
| TC-FR-23-1 | FR-23 | U | Factory builds a planned work order | Open, Medium, planned date = original date = target date | Pass |
| TC-FR-26-1 | FR-26 | U | Hold In Progress planned work: other technician, empty reason, supervisor with reason | 403, 400, then On Hold | Pass |
| TC-FR-26-2 | FR-26 | U | Urgent fault to a technician with planned work In Progress, not confirmed | `PmConflictException` with details, nothing changes, no event | Pass |
| TC-FR-26-3 | FR-26 | U | Same, confirmed | Urgent Assigned; planned On Hold, linked, notes kept, 2 events | Pass |
| TC-FR-26-4 | FR-26 | I | Same through the API | 409 `PM_CONFLICT` with planned work order details; after confirmation planned On Hold, linked, machine Under Maintenance | Pass |
| TC-FR-28-13 | FR-28 | I | Report with impact Stopped and with No impact | Machine Out of Order / Running at once (Observer) | Pass |
| TC-NFR-3-4 | NFR-3 | I | Technician comments | 403 `FORBIDDEN` | Pass |
| TC-NFR-3-5 | NFR-3 | I | Operator or technician assigns, rejects or changes priority | 403, status unchanged | Pass |
| TC-NFR-4-6 | NFR-4 | I | Report with empty fields | 400 with field errors for equipment, title, description, impact | Pass |
| TC-NFR-5-1 | NFR-5 | U | Generated names | UUID names, content stored as sent | Pass |
| TC-NFR-5-2 | NFR-5 | U | PDF named `photo.jpg`, GIF | `InvalidFileException` | Pass |
| TC-NFR-5-3 | NFR-5 | U | File over 5 MB, empty file | `InvalidFileException` | Pass |
| TC-NFR-5-4 | NFR-5 | I | Report with a PDF disguised as JPEG | 400 `INVALID_FILE`, no work order saved | Pass |
| TC-NFR-11-6 | NFR-11 | I | Rejected report | Still in the database | Pass |
| TC-NFR-12-1 | NFR-12 | U | Assign with an old version | `ConcurrentModificationException`, nothing changes | Pass |
| TC-NFR-12-2 | NFR-12 | I | Two supervisors change the same report with the same version | First 200, second 409 `CONCURRENT_MODIFICATION` | Pass |
| — | FR-17 | U | `WorkOrderStateTest`: one state class for every status; same technician refused | As described | Pass |
| — | — | U | `WorkOrderFactoryTest`: factory uses only the `PriorityStrategy` interface (mock) | Mock values used | Pass |

**Frontend (F)**

| Test file | Scenarios | Result |
|-----------|-----------|--------|
| `ReportFaultPage.test.jsx` | Only active equipment, search by part of the code; open faults on the machine shown before sending (FR-9); report with photo and safety risk, suggested priority shown; client validation incl. wrong photo type; server errors in Turkish (`INVALID_FILE`, `InactiveEquipment`); machine preselected from `?equipmentId=` | Pass |
| `MyReportsPage.test.jsx` | Own reports with status, priority, technician, target date and "Gecikmiş"; all open faults read-only; comment on own report, no comment box on others; page only for operators | Pass |
| `ReviewQueuePage.test.jsx` | New reports with reporter and actions; assign by specialty and workload; planned maintenance confirmation (FR-26); reassign needs reason; priority change; reject needs reason and stale version message; page only for supervisors | Pass |
| `faultUtils.test.js` | Photo type and size check; equipment search with Turkish letters; when a reason is required | Pass |
