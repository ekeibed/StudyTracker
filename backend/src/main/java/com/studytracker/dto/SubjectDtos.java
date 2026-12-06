package com.studytracker.dto;

import com.studytracker.service.GoalCalculator;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Request and response objects for subjects, documents and study logs. */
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

    /** One row of the dashboard (FR-06). */
    public record SubjectSummary(
            Long id,
            String name,
            LocalDate examDate,
            int documentCount,
            GoalCalculator.GoalResult goal) {
    }

    /** The subject page: summary plus its documents and study log. */
    public record SubjectDetail(
            Long id,
            String name,
            LocalDate examDate,
            GoalCalculator.GoalResult goal,
            List<DocumentResponse> documents,
            List<StudyLogResponse> logs) {
    }

    public record DocumentResponse(
            Long id,
            String fileName,
            int pageCount,
            long sizeBytes,
            Instant uploadedAt) {
    }

    public record StudyLogRequest(
            /* Optional: defaults to today when missing. */
            LocalDate studyDate,

            @NotNull(message = "Number of pages is required")
            @jakarta.validation.constraints.Min(value = 1, message = "Pages studied must be at least 1")
            @jakarta.validation.constraints.Max(value = 2000, message = "Pages studied must be at most 2000")
            Integer pagesStudied) {
    }

    public record StudyLogResponse(Long id, LocalDate studyDate, int pagesStudied) {
    }
}
