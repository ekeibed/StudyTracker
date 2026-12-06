# StudyTracker

A web application that turns a student's course material and exam date into a daily study plan.

## Project Overview
StudyTracker lets a student add the subjects they are preparing for, set each exam date and upload
the PDF lecture notes or book chapters for that subject. The system counts the pages automatically
and calculates how many pages the student must study each day to finish before the exam. When the
student records what they studied, the plan is recalculated.

Graduation project — Software Engineering, Altınbaş University, 2026–2027.

## Problem
Students usually know when their exam is, but not how much they must study each day to cover all of
the material in time. They underestimate the number of pages, study irregularly and cram in the last
days. General to-do apps and paper planners do not know how long the material is, so they cannot say
whether the student is on track.

## Objectives
- Calculate a realistic daily page goal from the student's own documents and exam date.
- Show progress for every subject in one place.
- Adapt the plan when the student falls behind or moves ahead.

## Main Features
| Feature | Requirement |
|---|---|
| Register and log in (passwords stored as BCrypt hashes) | FR-01, NFR-02 |
| Create, rename, re-date and delete subjects with an exam date | FR-02 |
| Upload PDF documents; pages counted automatically with Apache PDFBox | FR-03 |
| Daily page goal: pages left before today ÷ study days left, rounded up | FR-04 |
| Record pages studied per day; goal recalculated | FR-05 |
| Dashboard: progress, days left and today's goal for every subject | FR-06 |
| Each student can only see and change their own data | NFR-02 |

Example: 120 pages with 10 study days left gives **12 pages per day**. If the student studies only 6 pages
on day 1, the next day's goal becomes ⌈114 ÷ 9⌉ = **13 pages**.

## Architecture
![Architecture](docs/design/architecture.png)

1. The **React** app (in the browser) sends HTTP requests with a login token (JWT).
2. In the **Spring Boot** API, the security layer checks the token and the controllers validate input.
3. The services apply the rules: ownership checks, PDF validation, page counting (PDFBox) and the daily goal (`GoalCalculator`).
4. Data is stored in **MySQL**; uploaded PDFs are stored in an upload folder.

More: [component interfaces and REST API](docs/design/component-interfaces.md) ·
[design decisions](docs/design/design-decisions.md) · [data model](docs/design/er-diagram.png) ·
[upload sequence](docs/design/sequence-upload.png). Editable `.drawio` sources are in `docs/design/`.

## Technology Stack
| Part | Technology (version tested) | Why |
|---|---|---|
| Backend | Java 21, Spring Boot 3.3.5 (Web, Data JPA, Security, Validation) | Security, validation and database access as standard modules |
| Authentication | jjwt 0.12.6 (JWT), BCrypt | Stateless login for a separate frontend |
| PDF processing | Apache PDFBox 3.0.3 | Reliable page counting on the server |
| Database | MySQL 8.0 (H2 in-memory for automated tests) | Relational data with foreign keys |
| Frontend | React 18.3, React Router 6.28, Vite 5.4 | Component-based single-page app |
| Web server | nginx 1.27 (serves the React build, forwards `/api`) | One address for app and API |
| Testing | JUnit 5, Spring MockMvc, Playwright 1.48 | Unit, API and browser tests |
| Packaging / CI | Docker Compose, GitHub Actions | One-command start; tests on every push |

## Installation

### Option A — whole system with Docker (recommended)
**Prerequisites:** Git and Docker Desktop (or Docker Engine with Compose v2). Nothing else is needed.

```bash
git clone https://github.com/ekeibed/StudyTracker.git
cd StudyTracker
cp .env.example .env          # then open .env and set your own passwords and JWT_SECRET
docker compose up -d --build  # first build takes a few minutes (downloads Maven and npm packages)
```
Open **http://localhost:3000**. To stop: `docker compose down` (add `-v` to also delete the data).

### Option B — run the parts separately (for development)
**Prerequisites:** Java 21, Maven 3.9+, Node.js 20+, Docker (only for MySQL).

```bash
cp .env.example .env
docker compose up -d mysql                 # database only, on port 3306

cd backend
export DB_PASSWORD=<the DB_PASSWORD from .env>
mvn spring-boot:run                        # API on http://localhost:8080

cd ../frontend                             # in a second terminal
npm install
npm run dev                                # app on http://localhost:5173 (forwards /api to 8080)
```

## Configuration
| Variable | Used by | Default / example | Meaning |
|---|---|---|---|
| `DB_URL` | backend | `jdbc:mysql://localhost:3306/studytracker...` | Database connection |
| `DB_USERNAME`, `DB_PASSWORD` | backend, mysql | `studytracker` / set in `.env` | Database account |
| `MYSQL_ROOT_PASSWORD` | mysql | set in `.env` | MySQL root password |
| `JWT_SECRET` | backend | set in `.env` (≥ 32 characters) | Key that signs login tokens |
| `UPLOAD_DIR` | backend | `uploads` | Folder for uploaded PDFs |
| `CORS_ORIGINS` | backend | `http://localhost:5173` | Allowed frontend address in development |

`.env` is in `.gitignore`; only `.env.example` with placeholder values is committed.

## Running Tests
```bash
cd backend && mvn test                       # unit, API, access-control and performance tests (H2, no MySQL needed)
./e2e/api-smoke.sh http://localhost:3000     # API smoke test against the running system
cd e2e && npm install && npx playwright install chromium
BASE_URL=http://localhost:3000 node system-test.mjs   # browser system test, saves screenshots
```
GitHub Actions runs all of these on every push, plus a **fresh-clone reproducibility check**
(`e2e/reproducibility-check.sh`) that follows Option A in an empty folder.

## Usage
1. Create an account and log in.
2. Add a subject (for example *Bioinformatics*) with its exam date.
3. Open the subject and upload your PDF lecture notes — the page total appears.
4. Read **Today's goal** and study.
5. Record the pages you studied; the goal and progress update.
6. The dashboard shows all subjects, nearest exam first.

## Repository Structure
```
backend/                 Spring Boot API (src/main) and JUnit tests (src/test), Dockerfile
frontend/                React app, nginx config, Dockerfile
e2e/                     API smoke test, browser system test, reproducibility check, sample PDFs
docs/design/             Diagrams (+ editable .drawio), design decisions, interfaces and API
.github/workflows/ci.yml Build, tests, system test and reproducibility check on every push
docker-compose.yml       MySQL + backend + frontend
.env.example             Configuration template (no real secrets)
```

## Common Installation Problems
| Problem | Solution |
|---|---|
| `Set DB_PASSWORD in .env` when starting Docker | You have not created `.env`: run `cp .env.example .env`. |
| Port 3000, 3306 or 8080 already in use | Stop the other program, or change the left-hand port in `docker-compose.yml`. |
| Backend fails with `Access denied for user` | The `DB_PASSWORD` used by the backend differs from the one MySQL was first created with. Run `docker compose down -v` and start again. |
| `app.jwt.secret must be at least 32 characters long` | Use a longer `JWT_SECRET` in `.env`. |

## Known Limitations
- Every page counts as the same amount of work (a title slide counts like a page of theory).
- Only PDF files are supported; text inside the PDFs is not read yet.
- No reminders, calendar integration or mobile app.

## Future Improvements
- AI-generated practice exams from the uploaded documents (testing effect).
- Exclude page ranges or weight documents by difficulty.
- Reminders and calendar export.

## Authors
Mohamed Salem Ekeibed (220513033) — design, implementation and testing.
AI assistance (Claude) was used for code review, test design and documentation drafting, as allowed by the course; commits
with AI assistance are marked `Co-Authored-By: Claude`.

## References
1. Cepeda, N. J., et al. (2006). Distributed practice in verbal recall tasks. *Psychological Bulletin, 132*(3), 354–380. https://doi.org/10.1037/0033-2909.132.3.354
2. Roediger, H. L., & Karpicke, J. D. (2006). Test-enhanced learning. *Psychological Science, 17*(3), 249–255. https://doi.org/10.1111/j.1467-9280.2006.01693.x
3. Spring Boot reference documentation. https://docs.spring.io/spring-boot/
4. Apache PDFBox 3.0 migration guide. https://pdfbox.apache.org/3.0/migration.html
5. React documentation. https://react.dev/learn
6. Docker Compose documentation. https://docs.docker.com/compose/

## Current Status
Week 7 – Integrated system runs with one command (Docker Compose); fresh-clone reproducibility check added to CI.
