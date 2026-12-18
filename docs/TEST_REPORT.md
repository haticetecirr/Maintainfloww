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

## Module 4 – Work order lifecycle and audit log (İbrahim)

Result of the last run: backend 40 new tests (197 in total), 0 failures; frontend 21 new tests (82 in total), 0 failures.

| Test case | Req. | Type | Scenario | Expected result | Result |
|-----------|------|------|----------|-----------------|--------|
| TC-FR-17-3 | FR-17 | U | Assigned technician starts | Assigned → In Progress | Pass |
| TC-FR-17-4 | FR-17 | U | Other technician, supervisor or operator starts, resumes or completes | `ForbiddenException`, status unchanged | Pass |
| TC-FR-17-5 | FR-17 | U | Hold without reason, then with reason, then resume | Refused; On Hold; In Progress | Pass |
| TC-FR-17-6 | FR-17 | U | Technician / supervisor closes a completed work order | Refused / Closed with close time | Pass |
| TC-FR-17-7 | FR-17 | U | Send back without reason, by technician, by supervisor with reason | Refused, refused, In Progress; work record kept | Pass |
| TC-FR-17-8 | FR-17 | U | Each of the 7 lifecycle actions in each of the 6 other statuses (42 cases) | `InvalidTransitionException`, nothing changes | Pass |
| TC-FR-17-9 | FR-17 | U | Technician acts on a Closed or Rejected work order | `InvalidTransitionException` | Pass |
| TC-FR-17-10 | FR-17 | U | Refused action in the service | No event published, status unchanged | Pass |
| TC-FR-17-11 | FR-17 | I | Assign → start → work record → complete → close through the API | 200 at each step, statuses as in the table | Pass |
| TC-FR-17-12 | FR-17 | I | Hold without reason, with reason, resume, hold by supervisor | 400, 200 On Hold, 200 In Progress, 200 | Pass |
| TC-FR-17-13 | FR-17 | I | Send back without and with reason | 400, then 200 In Progress | Pass |
| TC-FR-17-14 | FR-17 | I | resume, complete, close, send back, reopen, hold on an Assigned work order | 409 `INVALID_TRANSITION`, still Assigned | Pass |
| TC-FR-18-1 | FR-18 | U | Reopen without reason, by technician, by supervisor; reopen twice | Refused, refused, Assigned to the same technician, count 1, then 2 | Pass |
| TC-FR-18-2 | FR-18 | U | Reopen in the service | `REOPENED` event with reason; new target date from now; not overdue | Pass |
| TC-FR-18-3 | FR-18 | I | Reopen without and with reason | 400; 200 Assigned, same technician, `reopenCount` 1, earlier work record kept | Pass |
| TC-FR-18-4 | FR-18 | I | History after reopen | Last entry `REOPENED`, Closed → Assigned, reason and supervisor name | Pass |
| TC-FR-19-2 | FR-19 | I | Technician lists own active work orders (`mine=true`) | Only own; Urgent before Low; location included | Pass |
| TC-FR-20-1 | FR-20 | U | Parts listed and "No parts used" selected | `ValidationException`, rule `PartsConflict` | Pass |
| TC-FR-20-2 | FR-20 | U | Save the record twice | Texts trimmed, empty text stored as empty, parts list replaced | Pass |
| TC-FR-20-3 | FR-20 | U | Technician saves a record with a part | Saved, part trimmed, no event, detail contains the record | Pass |
| TC-FR-20-4 | FR-20 | U | Save a draft in Assigned / On Hold, and after Completed / Closed | Saved; refused with `InvalidTransitionException` | Pass |
| TC-FR-20-5 | FR-20 | U | Other technician, supervisor or operator saves the record | `ForbiddenException`, nothing saved | Pass |
| TC-FR-20-6 | FR-20 | U | Parts with "No parts used" in the service | `PartsConflict` | Pass |
| TC-FR-20-7 | FR-20 | I | Save the record through the API | 200, record and part in the response with the new version | Pass |
| TC-FR-21-1 | FR-21 | U | Complete with findings, actions, note or parts missing | Refused naming the missing field; `PartsRequired` | Pass |
| TC-FR-21-2 | FR-21 | U | Complete with a part, and with "No parts used" | Completed, completion time set | Pass |
| TC-FR-21-3 | FR-21 | U | Complete before and after saving the record, then close | Refused, Completed, Closed | Pass |
| TC-FR-21-4 | FR-21 | I | Complete with empty record, without parts, with "No parts used" | 400 `findings`, 400 `PartsRequired`, 200 Completed | Pass |
| TC-FR-28-14 | FR-28 | I | Slowed fault: assigned, completed, closed | Machine Out of Order until closed, then Running; reopened Stopped fault Out of Order again | Pass |
| TC-FR-32-1 | FR-32 | U | Start in the service | `STATUS_CHANGED` event with actor, Assigned → In Progress | Pass |
| TC-FR-32-2 | FR-32 | U | Hold with spaces around the reason | Trimmed reason in the event | Pass |
| TC-FR-32-3 | FR-32 | U | Audit record from an event | Work order, user, action, time, old and new value, reason | Pass |
| TC-FR-32-4 | FR-32 | U | Stored values | User → full name, enum → name, date → ISO text | Pass |
| TC-FR-32-5 | FR-32 | U | Listener with `REASSIGNED` and `TARGET_DATE_PASSED` | One record with both technician names; nothing for target date passed | Pass |
| TC-FR-32-6 | FR-32 | I | Report, assign, change priority, reassign, start, hold; operator reads the history | 6 entries in order with user, role, time, old/new values and reasons | Pass |
| TC-FR-32-7 | FR-32 | I | Reopen is in the history | See TC-FR-18-4 | Pass |
| TC-FR-32-8 | FR-32 | I | History of an unknown work order; without token | 404 `NOT_FOUND`; 401 | Pass |
| TC-FR-33-1 | FR-33 | U | Methods of `AuditLogRepository` | Only `save` and two read methods, no update or delete | Pass |
| TC-FR-33-2 | FR-33 | U | `AuditLog` entity | No setters, `@Immutable` | Pass |
| TC-FR-33-3 | FR-33 | I | DELETE, PUT and POST on the history | 405 each time, number of records unchanged | Pass |
| TC-NFR-3-6 | NFR-3 | I | Operator / supervisor / other technician starts; technician / operator closes | 403 `FORBIDDEN`, status unchanged | Pass |
| TC-NFR-4-7 | NFR-4 | I | Part without name and with quantity 0 | 400 with field errors `parts[0].name`, `parts[0].quantity`; nothing saved | Pass |
| TC-NFR-12-3 | NFR-12 | U | Lifecycle action and record save with an old version | `ConcurrentModificationException`, nothing changes | Pass |
| TC-NFR-12-4 | NFR-12 | I | Supervisor holds with the version seen before the technician started | 409 `CONCURRENT_MODIFICATION` | Pass |

**Frontend (F)**

| Test file | Scenarios | Result |
|-----------|-----------|--------|
| `WorkOrderDetailPage.test.jsx` | Details, description, location and status history with Turkish values, users and reasons (FR-19, FR-32); one-tap start; completion blocked until findings, actions, note and parts are filled (FR-21); record with a part saved, then completed with the new version (FR-20, NFR-12); draft with "No parts used" before starting; hold needs a reason; supervisor sees the record read-only and closes after confirmation; reopen with reason shows who, when and why (FR-18); server error shown in Turkish; operator and other technician see no buttons | Pass |
| `MyWorkOrdersPage.test.jsx` | Technician's active and finished work orders with "Gecikmiş" (FR-19, FR-24); "Ayrıntılar" opens the work order page; supervisor list starts with work waiting for a check; each list only for its role | Pass |
| `workOrderUtils.test.js` | Buttons per role and status (FR-17 table); who edits the record; FR-21 check only when completing; invalid part; quantity with comma; audit values in Turkish and last reopen | Pass |

## Module 5 – Planned maintenance, notifications and dashboard (Arda)

Result of the last run: backend 50 new tests (247 in total), 0 failures; frontend 21 new tests (103 in total), 0 failures.

| Test case | Req. | Type | Scenario | Expected result | Result |
|-----------|------|------|----------|-----------------|--------|
| TC-FR-23-1 | FR-23 | U | Daily job on 18.12 | Asks for equipment due until 25.12 (7 days ahead) | Pass |
| TC-FR-23-2 | FR-23 | U | One equipment due | Planned work order Open, Medium, planned date = next maintenance date, target 23:59; `CREATED` event without actor | Pass |
| TC-FR-23-3 | FR-23 | U | Nothing due | Nothing saved, no event | Pass |
| TC-FR-23-4 | FR-23 | I | Equipment due in 7 days and in 8 days; job runs twice | One Open planned work order for the first, none for the second | Pass |
| TC-FR-23-5 | FR-23 | I | Planned work order created by the job | Supervisor gets `PM_CREATED`; history shows `CREATED` by the system | Pass |
| TC-FR-23-6 | FR-23 | I | Inactive equipment due | No planned work order | Pass |
| TC-FR-23-7 | FR-23 | F | Supervisor assigns a planned work order from "Atama bekleyenler" | Assign request with technician and version; success message | Pass |
| TC-FR-24-1 | FR-24 | U | Overdue job | Flag set, `TARGET_DATE_PASSED` event without actor; only pending statuses asked | Pass |
| TC-FR-24-2 | FR-24 | I | Overdue planned work order; job runs twice | One `TARGET_DATE_PASSED` for the technician and for the supervisor; `overdue` true in lists; not in the audit log | Pass |
| TC-FR-25-1 | FR-25 | U | Planned work order completed today, interval 90 | Last = today, next = today + 90 | Pass |
| TC-FR-25-2 | FR-25 | U | Listener with other status changes, other events and a completed fault | Dates not touched | Pass |
| TC-FR-25-3 | FR-25 | I | Assign, start, record, complete a planned work order through the API | Machine Under Maintenance while in progress; then dates updated, Running; supervisors get `COMPLETED`; not postponed any more | Pass |
| TC-FR-27-1 | FR-27 | U | Supervisor sets a new date with reason | New planned and target date, original kept, overdue flag reset, `PLANNED_DATE_CHANGED` event with old/new date and trimmed reason | Pass |
| TC-FR-27-2 | FR-27 | U | Today as new date, blank reason | Allowed, reason null | Pass |
| TC-FR-27-3 | FR-27 | U | Past date / same date / fault work order / Completed or Closed | `PastDate` / `SameDate` / `NotPlanned` / `InvalidTransitionException`; no event | Pass |
| TC-FR-27-4 | FR-27 | I | Late planned work order in the postponed list (operator) | Listed with original date, days late and overdue | Pass |
| TC-FR-27-5 | FR-27 | I | New date by technician, past date, empty date, old version, then valid | 403, 400 `PastDate`, 400, 409, 200; leaves the list; history has old/new date and reason | Pass |
| TC-FR-27-6 | FR-27 | I | New date for a fault work order | 400 `NotPlanned` | Pass |
| TC-FR-27-7 | FR-26, FR-27 | I | Planned work in progress interrupted by an urgent fault (confirmed) | Not postponed before; then On Hold, postponed, linked to the urgent work order | Pass |
| TC-FR-27-8 | FR-27 | F | Postponed list | Original and new date, "3 gün gecikti", "Gecikmiş", link to the urgent work order | Pass |
| TC-FR-27-9 | FR-27 | F | Supervisor sets a new date: empty, past, valid; server `SameDate` | Turkish errors; request with date, reason and version; list reloaded | Pass |
| TC-FR-29-1 | FR-29 | U | Each row of the FR-29 table (new fault, planned created, assigned, reassigned, priority, completed, closed, rejected, reopened, target date passed) | Exactly the listed recipients and types | Pass |
| TC-FR-29-2 | FR-29 | U | Urgent / not urgent new fault | `urgent` true / false | Pass |
| TC-FR-29-3 | FR-29 | U | Own action, inactive user, unassigned priority change, closed planned work order, date change | Nobody notified | Pass |
| TC-FR-29-4 | FR-29 | I | Operator reports a Stopped fault | Supervisor gets `NEW_FAULT`, urgent, unread, with title and equipment; operator gets nothing | Pass |
| TC-FR-29-5 | FR-29 | I | Assign to tech1, reassign to tech2 | tech1 `ASSIGNED` then `UNASSIGNED`, tech2 `ASSIGNED`; nothing about other work | Pass |
| TC-FR-29-6 | FR-29 | I | Supervisor rejects a report | Operator gets `REJECTED` | Pass |
| TC-FR-29-7 | FR-29 | I | Mark someone else's notification, own one, then all | 404 and unchanged; read, count − 1; count 0 | Pass |
| TC-FR-29-8 | FR-29 | I | DELETE on notifications; no token | 405; 401 | Pass |
| TC-FR-29-9 | FR-29 | F | Notifications page and bell | Turkish texts, unread and urgent highlighted; opening marks read and shows the work order; mark all; bell count polled every 30 s | Pass |
| TC-FR-30-1 | FR-30 | U | Figures and dates | Open/overdue use pending statuses; planned due from today to today + 7; workload rows mapped | Pass |
| TC-FR-30-2 | FR-30 | I | Add a stopped fault, an overdue fault, reopened, On Hold, planned due, planned late, planned done | Open + 6, overdue + 2, each item in its list, completed one in none; workload 1 and 0 | Pass |
| TC-FR-30-3 | FR-30, FR-31 | I | Critical machine with 2 faults | In `repeatedFailures` | Pass |
| TC-FR-30-4 | FR-30 | I | Every role / no token | 200 / 401 | Pass |
| TC-FR-30-5 | FR-30 | F | Dashboard on the home page | Tiles with values, red tiles when > 0, links to equipment and work orders, workload with zero, error message | Pass |

**Frontend (F)**

| Test file | Scenarios | Result |
|-----------|-----------|--------|
| `DashboardPage.test.jsx` | All figures of FR-30, red tiles, links, technician workload, welcome text kept, error shown | Pass |
| `NotificationsPage.test.jsx` | Turkish list, unread/urgent highlight, open marks read, read-all, empty list, bell count and 30-second polling | Pass |
| `PlannedMaintenancePage.test.jsx` | Postponed list, supervisor-only actions, new date with checks and server error, assign planned work, all planned work, empty list | Pass |
| `maintenanceUtils.test.js` | Local date for the date input; rescheduled check | Pass |
