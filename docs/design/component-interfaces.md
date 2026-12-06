# Components and interfaces

## Components

| # | Component | Responsibility / main input | Output / connection |
|---|---|---|---|
| 1 | React web app (`frontend/`) | Shows login, dashboard and subject pages; takes form input and PDF files from the student. | Sends HTTP requests to the REST API; displays JSON responses and error messages. Runs in the student's browser. |
| 2 | Security layer (`JwtAuthFilter`, `SecurityConfig`) | Reads the bearer token of every request and checks its signature and expiry. | Passes the user id to the controllers, or answers 401. |
| 3 | REST controllers (`AuthController`, `SubjectController`) | Receive HTTP requests, validate the request body (Bean Validation). | Call the services; return JSON and HTTP status codes. |
| 4 | Services (`AuthService`, `SubjectService`) | Business rules: registration, ownership checks, upload validation, progress records. | Use the repositories, `PdfPageCounter`, `FileStorageService` and `GoalCalculator`. |
| 5 | `GoalCalculator` | Total pages, pages studied, today's date, exam date. | Daily goal, pages left today, days left, progress %, status (FR-04). Pure Java, no database. |
| 6 | `PdfPageCounter` (Apache PDFBox) | PDF bytes. | Number of pages, or a clear error for invalid / protected files. |
| 7 | `FileStorageService` | PDF bytes. | File saved under a random name in the upload folder. |
| 8 | Repositories (Spring Data JPA) | Entity objects and queries. | SQL to MySQL. |
| 9 | MySQL 8 | Tables `users`, `subjects`, `documents`, `study_logs`. | Stored data. Runs on the server (Docker container in development). |

**Boundaries.** Only the React app runs on the student's device and it is not trusted: every rule (validation, ownership, page count, goal) is enforced again on the server. The Spring Boot application, MySQL and the upload folder run on the server side. There are no external services in the first version (the AI exam feature would add one later).

## REST API

All endpoints except register and login need `Authorization: Bearer <token>`.

| Method | Path | Request | Success response | Requirement |
|---|---|---|---|---|
| POST | `/api/auth/register` | `{name, email, password}` | 201 `{token, user}` | FR-01 |
| POST | `/api/auth/login` | `{email, password}` | 200 `{token, user}` | FR-01 |
| GET | `/api/auth/me` | – | 200 `{id, name, email}` | FR-01 |
| GET | `/api/subjects` | – | 200 list of subjects with goal (dashboard) | FR-06 |
| POST | `/api/subjects` | `{name, examDate}` | 201 subject detail | FR-02 |
| GET | `/api/subjects/{id}` | – | 200 subject detail (goal, documents, logs) | FR-02, FR-04 |
| PUT | `/api/subjects/{id}` | `{name, examDate}` | 200 subject detail | FR-02 |
| DELETE | `/api/subjects/{id}` | – | 204 | FR-02 |
| POST | `/api/subjects/{id}/documents` | multipart `file` (PDF ≤ 20 MB) | 201 `{id, fileName, pageCount, sizeBytes, uploadedAt}` | FR-03 |
| DELETE | `/api/subjects/{id}/documents/{docId}` | – | 204 | FR-03 |
| POST | `/api/subjects/{id}/logs` | `{pagesStudied, studyDate?}` | 201 subject detail with recalculated goal | FR-05 |
| DELETE | `/api/subjects/{id}/logs/{logId}` | – | 200 subject detail | FR-05 |

### Example: upload a PDF

```
POST /api/subjects/7/documents
Authorization: Bearer eyJhbGciOi...
Content-Type: multipart/form-data; boundary=...

file = chapter-1.pdf (42 pages)
```

```json
HTTP/1.1 201 Created
{ "id": 3, "fileName": "chapter-1.pdf", "pageCount": 42, "sizeBytes": 10569, "uploadedAt": "2026-11-23T15:02:11Z" }
```

### Error format

```json
HTTP/1.1 400 Bad Request
{ "timestamp": "...", "status": 400, "message": "Only PDF files are supported" }
```

Validation errors also contain `errors`, e.g. `{"email": "Email address is not valid"}`. Another user's subject returns **404** (not 403), so the API does not reveal which subject ids exist.

## Data dictionary

| Table | Field | Type | Notes |
|---|---|---|---|
| users | email | VARCHAR(150) | unique, stored in lower case |
| users | password_hash | VARCHAR(255) | BCrypt hash; the plain password is never stored |
| subjects | exam_date | DATE | must be in the future when saved |
| documents | page_count | INT | counted by PDFBox at upload |
| documents | stored_file_name | VARCHAR(255) | random UUID name in the upload folder |
| study_logs | study_date | DATE | today or earlier |
| study_logs | pages_studied | INT | 1 – 2000 |

Daily goals are **not stored**; they are calculated from these tables each time (see `GoalCalculator`).
