package com.studytracker.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** NFR-01: upload + page count + updated goal in under 5 seconds for PDFs up to 300 pages. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PerformanceTest extends ApiTestSupport {

    @ParameterizedTest(name = "PT-01 NFR-01 upload of a {0}-page PDF completes in under 5 seconds")
    @ValueSource(ints = {10, 100, 300})
    @DisplayName("PT-01 NFR-01 upload timing")
    void uploadIsFastEnough(int pages) throws Exception {
        String token = registerAndGetToken();
        long id = createSubject(token, "Timing", LocalDate.now().plusDays(10));
        MockMultipartFile file = pdf("timing-" + pages + ".pdf", pages);

        long start = System.nanoTime();
        upload(token, id, file).andExpect(status().isCreated()).andExpect(jsonPath("$.pageCount", is(pages)));
        mvc.perform(get("/api/subjects/{id}", id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.goal.totalPages", is(pages)));
        long millis = (System.nanoTime() - start) / 1_000_000;

        System.out.printf("NFR-01 timing: %d pages -> %d ms%n", pages, millis);
        assertTrue(millis < 5000, "Upload of " + pages + " pages took " + millis + " ms");
    }
}
