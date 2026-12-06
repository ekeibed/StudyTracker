package com.studytracker.controller;

import com.studytracker.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API tests for registration and login (FR-01, NFR-02). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiTest extends ApiTestSupport {

    @Autowired
    private UserRepository users;

    @Test
    @DisplayName("IT-01 Register returns a token and the user can call /me with it")
    void registerThenMe() throws Exception {
        String token = registerAndGetToken();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Test Student")));
    }

    @Test
    @DisplayName("IT-02 Login with the correct password succeeds")
    void loginSucceeds() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ali\",\"email\":\"ali@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ALI@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email", is("ali@example.com")));
    }

    @Test
    @DisplayName("IT-03 Login with a wrong password is rejected with 401")
    void wrongPasswordRejected() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Sara\",\"email\":\"sara@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sara@example.com\",\"password\":\"wrong-pass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", is("Email or password is incorrect")));
    }

    @Test
    @DisplayName("IT-04 Registering the same email twice returns 409")
    void duplicateEmail() throws Exception {
        String body = "{\"name\":\"Omar\",\"email\":\"omar@example.com\",\"password\":\"password123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("IT-05 Invalid registration (bad email, short password) returns 400 with messages")
    void invalidRegistration() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"not-an-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email", is("Email address is not valid")))
                .andExpect(jsonPath("$.errors.password", is("Password must be between 8 and 72 characters")));
    }

    @Test
    @DisplayName("IT-06 NFR-02: the password is stored only as a BCrypt hash")
    void passwordIsHashed() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Lina\",\"email\":\"lina@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
        String hash = users.findByEmailIgnoreCase("lina@example.com").orElseThrow().getPasswordHash();
        assertNotEquals("password123", hash);
        assertTrue(hash.startsWith("$2a$") || hash.startsWith("$2b$"), "Expected a BCrypt hash");
    }

    @Test
    @DisplayName("IT-07 Requests without a token are rejected with 401")
    void noToken() throws Exception {
        mvc.perform(get("/api/subjects")).andExpect(status().isUnauthorized());
    }
}
