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
