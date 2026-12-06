package com.studytracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Helpers shared by the API tests: register a user, create a subject, upload a PDF. */
abstract class ApiTestSupport {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    protected String registerAndGetToken() throws Exception {
        String email = "student-" + UUID.randomUUID() + "@example.com";
        String body = """
                {"name":"Test Student","email":"%s","password":"password123"}
                """.formatted(email);
        MvcResult result = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return read(result).get("token").asText();
    }

    protected long createSubject(String token, String name, LocalDate examDate) throws Exception {
        String body = """
                {"name":"%s","examDate":"%s"}
                """.formatted(name, examDate);
        MvcResult result = mvc.perform(post("/api/subjects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return read(result).get("id").asLong();
    }

    protected MockMultipartFile pdf(String name, int pages) throws Exception {
        return new MockMultipartFile("file", name, "application/pdf", TestPdfs.withPages(pages));
    }

    protected org.springframework.test.web.servlet.ResultActions upload(String token, long subjectId,
                                                                          MockMultipartFile file) throws Exception {
        return mvc.perform(multipart("/api/subjects/{id}/documents", subjectId)
                .file(file)
                .header("Authorization", "Bearer " + token));
    }

    protected JsonNode read(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString());
    }
}
