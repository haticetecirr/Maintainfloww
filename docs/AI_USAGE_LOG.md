# AI Usage Log

The course allows AI tools for help with parts of the code. The team is responsible for every
line and must be able to explain it. Each member adds their own entries.

| # | Member | Date | Tool and model | Purpose | Prompt (summary) | What was used and how it was checked |
|---|--------|------|----------------|---------|------------------|----------------------------------------|
| 1 | Hatice | 17.12.2026 | Claude Code, Claude Opus 5.5 (`claude-opus-5-5`) | Module 1 – project skeleton, JWT login, user management, shared entities, tests | "Build my module (users, login, infrastructure) following our SRS and design document; split the work into branches; keep it simple but complete." | Generated the skeleton, backend, frontend and tests on branch `feature/hatice-auth-infra`. Checked by running all tests (backend 50, frontend 24, all passing) and by trying login and user management in the browser. *Add: screenshots of the prompt and response, what you changed yourself, and limitations noticed.* |
| 2 | Azra | 17.12.2026 | Claude Code, Claude Opus 5.5 (`claude-opus-5-5`) | Module 2 – equipment register, search and filter, detail and history page, automatic equipment status (Observer), repeated-failure detection, tests | "Write my module (equipment management) on top of module 1, following our SRS and design document; backend, React pages, unit and integration tests; keep it simple but complete." | Generated the code on branch `feature/azra-equipment`; committed and pushed by Azra from her own account. Checked by running all tests (backend 91, frontend 41, all passing) and by trying the list, filters, create/edit/deactivate and the detail page in the browser. *Add: screenshots of the prompt and response, what you changed yourself, and limitations noticed.* |
| 3 | Beliz | 18.12.2026 | Claude Code, Claude Opus 5.5 (`claude-opus-5-5`) | Module 3 – fault reporting with photo, duplicate warning, own reports and comments, review queue, priority suggestion (Strategy), work order creation (Factory), assign / reassign / reject (State), urgent fault during planned maintenance, tests | "Write my module (fault reporting, priority and assignment) on top of modules 1 and 2, following our SRS and design document; backend, React pages, unit and integration tests; keep it simple but complete." | Generated the code on branch `feature/beliz-fault-reporting`; committed and pushed by Beliz from her own account. Checked by running all tests (backend 157, frontend 61, all passing) and by reporting a fault, commenting, assigning and rejecting in the browser. *Add: screenshots of the prompt and response, what you changed yourself, and limitations noticed.* |

## Limitations observed (fill in)

- Hallucinations or wrong code:
- Security points that had to be verified:
- What we would not let the AI decide alone:
