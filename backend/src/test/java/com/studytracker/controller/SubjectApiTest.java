package com.studytracker.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API / integration tests for subjects, uploads, progress and the dashboard. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SubjectApiTest extends ApiTestSupport {

    private final LocalDate today = LocalDate.now();

    @Test
    @DisplayName("IT-08 US-01 AC1: a subject with a future exam date is created with correct days left")
    void createSubject() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Bioinformatics", today.plusDays(14));
        mvc.perform(get("/api/subjects/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Bioinformatics")))
                .andExpect(jsonPath("$.goal.daysUntilExam", is(14)))
                .andExpect(jsonPath("$.goal.status", is("NO_DOCUMENTS")));
    }

    @Test
    @DisplayName("IT-09 US-01 AC2: an exam date in the past is rejected and nothing is saved")
    void pastExamDateRejected() throws Exception {
        String token = registerAndGetToken();
        mvc.perform(post("/api/subjects").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Old exam\",\"examDate\":\"" + today.minusDays(1) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Exam date must be in the future")));
        mvc.perform(get("/api/subjects").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("IT-10 US-02 AC1: uploading a 42-page PDF sets the subject total to 42 pages")
    void uploadCountsPages() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Networks", today.plusDays(10));
        upload(token, id, pdf("lecture-1.pdf", 42))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pageCount", is(42)));
        mvc.perform(get("/api/subjects/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.goal.totalPages", is(42)))
                .andExpect(jsonPath("$.documents", hasSize(1)));
    }

    @Test
    @DisplayName("IT-11 US-02 AC2: a non-PDF file is rejected with 'Only PDF files are supported'")
    void nonPdfRejected() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Networks", today.plusDays(10));
        MockMultipartFile docx = new MockMultipartFile("file", "notes.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "PK fake word file".getBytes());
        upload(token, id, docx)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Only PDF files are supported")));
        mvc.perform(get("/api/subjects/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.goal.totalPages", is(0)));
    }

    @Test
    @DisplayName("IT-12 A file named .pdf that is not really a PDF is rejected")
    void fakePdfRejected() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Networks", today.plusDays(10));
        upload(token, id, new MockMultipartFile("file", "fake.pdf", "application/pdf", "hello".getBytes()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Only PDF files are supported")));
    }

    @Test
    @DisplayName("IT-13 An empty upload is rejected")
    void emptyUploadRejected() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Networks", today.plusDays(10));
        upload(token, id, new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Please choose a file to upload")));
    }

    @Test
    @DisplayName("IT-14 US-03 AC1: 120 pages with 10 days left gives a goal of 12 pages")
    void dailyGoal() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Algorithms", today.plusDays(10));
        upload(token, id, pdf("part-1.pdf", 70)).andExpect(status().isCreated());
        upload(token, id, pdf("part-2.pdf", 50)).andExpect(status().isCreated());
        mvc.perform(get("/api/subjects/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.goal.totalPages", is(120)))
                .andExpect(jsonPath("$.goal.studyDaysLeft", is(10)))
                .andExpect(jsonPath("$.goal.dailyGoal", is(12)));
    }

    @Test
    @DisplayName("IT-15 US-03 AC2: 6 pages logged yesterday -> today's goal is 13 (114 / 9 rounded up)")
    void recalculation() throws Exception {
        String token = registerAndGetToken();
        // Exam in 9 days from today is the same situation as "day 2" of a 10-day plan.
        long id = createSubject(token, "Algorithms", today.plusDays(9));
        upload(token, id, pdf("book.pdf", 120)).andExpect(status().isCreated());
        mvc.perform(post("/api/subjects/{id}/logs", id).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studyDate\":\"" + today.minusDays(1) + "\",\"pagesStudied\":6}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.goal.remainingPages", is(114)))
                .andExpect(jsonPath("$.goal.dailyGoal", is(13)));
    }

    @Test
    @DisplayName("IT-16 FR-05: logging pages today reduces what is left for today")
    void logToday() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Algorithms", today.plusDays(10));
        upload(token, id, pdf("book.pdf", 120)).andExpect(status().isCreated());
        mvc.perform(post("/api/subjects/{id}/logs", id).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pagesStudied\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.goal.dailyGoal", is(12)))
                .andExpect(jsonPath("$.goal.leftForToday", is(7)))
                .andExpect(jsonPath("$.goal.progressPercent", is(4)));
    }

    @Test
    @DisplayName("IT-17 Invalid progress: 0 pages and future dates are rejected")
    void invalidLogs() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Algorithms", today.plusDays(10));
        mvc.perform(post("/api/subjects/{id}/logs", id).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pagesStudied\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Pages studied must be at least 1")));
        mvc.perform(post("/api/subjects/{id}/logs", id).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studyDate\":\"" + today.plusDays(1) + "\",\"pagesStudied\":5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("You cannot record study for a future date")));
    }

    @Test
    @DisplayName("IT-18 FR-06: the dashboard lists subjects ordered by exam date with progress")
    void dashboard() throws Exception {
        String token = registerAndGetToken();
        createSubject(token, "Later exam", today.plusDays(30));
        long soon = createSubject(token, "Sooner exam", today.plusDays(5));
        upload(token, soon, pdf("notes.pdf", 10)).andExpect(status().isCreated());
        mvc.perform(get("/api/subjects").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name", is("Sooner exam")))
                .andExpect(jsonPath("$[0].documentCount", is(1)))
                .andExpect(jsonPath("$[0].goal.dailyGoal", is(2)));
    }

    @Test
    @DisplayName("IT-19 FR-02: a subject can be renamed and deleted")
    void updateAndDelete() throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Typo nmae", today.plusDays(10));
        mvc.perform(put("/api/subjects/{id}", id).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Correct name\",\"examDate\":\"" + today.plusDays(12) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Correct name")));
        mvc.perform(delete("/api/subjects/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/subjects/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("IT-20 NFR-02: user B cannot read, change or upload to user A's subject")
    void accessControl() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();
        long aliceSubject = createSubject(alice, "Alice's subject", today.plusDays(10));

        mvc.perform(get("/api/subjects/{id}", aliceSubject).header("Authorization", "Bearer " + bob))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/subjects/{id}", aliceSubject).header("Authorization", "Bearer " + bob))
                .andExpect(status().isNotFound());
        upload(bob, aliceSubject, pdf("x.pdf", 3)).andExpect(status().isNotFound());
        mvc.perform(get("/api/subjects").header("Authorization", "Bearer " + bob))
                .andExpect(jsonPath("$", hasSize(0)));
        // Alice still sees her subject unchanged.
        mvc.perform(get("/api/subjects/{id}", aliceSubject).header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk());
    }
}
