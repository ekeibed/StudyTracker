package com.studytracker.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Request and response objects for subjects and documents. */
public final class SubjectDtos {

    private SubjectDtos() {
    }

    public record SubjectRequest(
            @NotBlank(message = "Subject name is required")
            @Size(max = 120, message = "Subject name must be at most 120 characters")
            String name,

            @NotNull(message = "Exam date is required")
            @Future(message = "Exam date must be in the future")
            LocalDate examDate) {
    }

    public record SubjectSummary(
            Long id,
            String name,
            LocalDate examDate,
            int documentCount,
            int totalPages,
            long daysUntilExam) {
    }

    public record SubjectDetail(
            Long id,
            String name,
            LocalDate examDate,
            int totalPages,
            long daysUntilExam,
            List<DocumentResponse> documents) {
    }

    public record DocumentResponse(
            Long id,
            String fileName,
            int pageCount,
            long sizeBytes,
            Instant uploadedAt) {
    }
}
