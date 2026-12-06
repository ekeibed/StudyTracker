# Design decisions (Architecture Decision Records)

Each record states the issue, the option selected, the main alternative, the reason / trade-off and a reference.

## ADR-01 — Backend framework

| Field | Decision |
|---|---|
| Issue | The system needs a REST API with authentication, validation, database access and file upload. |
| Selected option | **Java 21 + Spring Boot 3** (Spring Web, Spring Data JPA, Spring Security, Bean Validation). |
| Alternative | Node.js + Express. |
| Reason / trade-off | Spring Boot provides security, validation, JPA and multipart upload as standard starters, so less custom code is needed for FR-01 and NFR-02. It is also the stack I use in my internship. Trade-off: slower start-up and more configuration than Express. |
| Reference | https://docs.spring.io/spring-boot/ and https://docs.spring.io/spring-security/reference/ |

## ADR-02 — Database

| Field | Decision |
|---|---|
| Issue | Users, subjects, documents and study logs must be stored and linked to each other. |
| Selected option | **MySQL 8** (relational) accessed through JPA/Hibernate. |
| Alternative | MongoDB (document database). |
| Reason / trade-off | The data is naturally relational (a user has subjects; a subject has documents and logs). Foreign keys and cascading deletes keep it consistent, and sums of pages are simple queries. Trade-off: the schema must be changed when new fields are added. |
| Reference | https://dev.mysql.com/doc/refman/8.0/en/create-table-foreign-keys.html |

## ADR-03 — Where PDF pages are counted

| Field | Decision |
|---|---|
| Issue | FR-03 requires the page count of each uploaded PDF. It could be counted in the browser or on the server. |
| Selected option | **On the server with Apache PDFBox 3.** |
| Alternative | In the browser with pdf.js, sending only the number to the server. |
| Reason / trade-off | The server must not trust a number sent by the client, and the PDF is needed on the server anyway for the later AI-exam feature. PDFBox also detects corrupt and password-protected files. Trade-off: the whole file is uploaded before the count is known (limited to 20 MB). |
| Reference | https://pdfbox.apache.org/3.0/migration.html (Loader.loadPDF in PDFBox 3) |

## ADR-04 — Authentication

| Field | Decision |
|---|---|
| Issue | Every API request must be linked to the logged-in student (NFR-02). |
| Selected option | **Stateless JSON Web Token (JWT)** sent as `Authorization: Bearer <token>`; passwords hashed with BCrypt. |
| Alternative | Server-side HTTP sessions with a cookie. |
| Reason / trade-off | The React app and the API run on different ports during development; a bearer token avoids cookie/CSRF configuration and keeps the server stateless. Trade-off: a token cannot be revoked before it expires (24 h), so the expiry is kept short. |
| Reference | https://datatracker.ietf.org/doc/html/rfc7519 |

## ADR-05 — Where uploaded files are kept

| Field | Decision |
|---|---|
| Issue | Uploaded PDFs must be kept for later use. |
| Selected option | **Files on disk** in a configurable upload folder; the database stores only the file name and page count. |
| Alternative | Store the PDF bytes in a MySQL BLOB column. |
| Reason / trade-off | Keeps the database small and backups fast. Trade-off: the folder must be backed up together with the database, and deleting a subject must also delete its files (handled in `SubjectService.deleteSubject`). |
| Reference | https://docs.spring.io/spring-boot/reference/web/servlet.html (multipart file upload) |

## Design change made during implementation (Week 5)

**Today's goal is fixed at the start of the day.** The Week 2 rule was "remaining pages ÷ remaining days". Applied literally, logging 12 pages in the morning would immediately lower the same day's goal (108 ÷ 10 = 11), which is confusing. The implemented rule computes today's goal from the pages left *before today* and shows separately how many pages are still to do today. The US-03 examples (12 pages; then 13 after only 6 pages on day 1) still hold.
