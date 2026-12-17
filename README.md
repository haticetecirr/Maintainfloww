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
