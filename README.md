# StudyTracker

## Project Description
Students often know their exam date but not how much they need to study each day.
StudyTracker lets a student add subjects, set exam dates and upload study documents.
It counts the pages and calculates a daily study goal so the student finishes before the exam.

## Objective
Build a web application that turns course material and an exam date into a clear daily
study plan, tracks progress, and adjusts the plan when the student falls behind.

## Target Users
University and high-school students preparing for exams, and self-learners preparing
for certificates or language exams.

## Technologies
| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.3 (Web, Data JPA, Security, Validation) |
| Authentication | JSON Web Tokens (jjwt 0.12), BCrypt password hashing |
| PDF page counting | Apache PDFBox 3.0 |
| Database | MySQL 8 (H2 in-memory for automated tests) |
| Frontend | React 18, React Router 6, Vite 5 |
| Testing | JUnit 5, Spring MockMvc, Playwright (browser system test) |
| CI | GitHub Actions (build, tests, system test with screenshots) |

## Features (current version)
- Register and log in (FR-01)
- Create, rename, re-date and delete subjects with an exam date (FR-02)
- Upload PDF documents; pages are counted automatically (FR-03)
- Daily page goal for each subject: pages left before today ÷ study days left, rounded up (FR-04)
- Record pages studied per day; the goal is recalculated (FR-05)
- Dashboard with every subject's progress, days left and today's goal (FR-06)

### Known limitations
- Every page counts as the same amount of work (a title slide counts like a page of theory).
- Only PDF files are supported; scanned PDFs are counted but their text is not read.
- No reminders, calendar sync or mobile app yet. The AI practice exam is planned for a later version.

## Architecture
![Architecture](docs/design/architecture.png)

The React app sends HTTP requests with a login token to the Spring Boot API. The security layer checks
the token, controllers validate the input, services apply the rules (ownership, PDF checks, daily goal),
PDFBox counts pages, files are stored on disk and data is stored in MySQL.
Details: [component interfaces](docs/design/component-interfaces.md),
[design decisions](docs/design/design-decisions.md), [data model](docs/design/er-diagram.png),
[upload sequence](docs/design/sequence-upload.png).

## How to run

### Requirements
- Java 21 and Maven 3.9+
- Node.js 20+
- Docker (for the MySQL database) — or your own MySQL 8 server

### 1. Start the database
```bash
docker compose up -d
```
This starts MySQL on port 3306 with database/user/password `studytracker`.

### 2. Start the backend (port 8080)
```bash
cd backend
mvn spring-boot:run
```
Settings can be changed with environment variables (see `backend/.env.example`), for example
`DB_PASSWORD`, `JWT_SECRET` and `UPLOAD_DIR`.

### 3. Start the frontend (port 5173)
```bash
cd frontend
npm install
npm run dev
```
Open http://localhost:5173, create an account, add a subject and upload a PDF.

## How to test
```bash
cd backend && mvn test                 # unit + API + performance tests (uses H2, no MySQL needed)
./e2e/api-smoke.sh http://localhost:8080   # API smoke test against a running backend
cd e2e && npm install && npx playwright install chromium && BASE_URL=http://localhost:5173 node system-test.mjs
```
Every push runs all of these on GitHub Actions (see the **Actions** tab). The system-test job
uploads screenshots and API responses as the `system-test-evidence` artifact.

## Repository structure
```
backend/            Spring Boot REST API (src/main) and tests (src/test)
frontend/           React web app
e2e/                API smoke test, browser system test, sample files
docs/design/        Architecture, data model and sequence diagrams (+ editable .drawio), ADRs, interfaces
docs/development-stages.md   Development stages 1–4 with evidence and commits
docs/weekly-progress/        Weekly progress logs
evidence/           Screenshots and test outputs used in the report
```

## Current Status
Week 6 – Core features implemented and tested (unit, API, performance and browser system tests).
Next: Week 7 – reproducible installation and integration (Docker for the whole system).
