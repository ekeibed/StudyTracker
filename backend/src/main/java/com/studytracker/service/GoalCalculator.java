package com.studytracker.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Calculates the daily page goal for a subject (FR-04).
 *
 * <p>Rules:
 * <ul>
 *   <li>Study days left = days from today up to and including the day before the exam.</li>
 *   <li>Today's goal is fixed at the start of the day: it uses the pages that were still left
 *       before today, so logging pages today does not move today's target.</li>
 *   <li>Daily goal = pages left before today / study days left, rounded up.</li>
 * </ul>
 *
 * <p>Example: 120 pages, nothing studied, exam in 10 days -> 12 pages per day.
 * If only 6 pages are studied on day 1, the next day the goal is ceil(114 / 9) = 13.
 *
 * <p>This class has no Spring or database dependencies so it can be unit tested on its own.
 */
public final class GoalCalculator {

    private GoalCalculator() {
    }

    /**
     * @param totalPages          pages of all documents in the subject
     * @param studiedBeforeToday  pages recorded on days before today
     * @param studiedToday        pages recorded today
     * @param today               the current date
     * @param examDate            the exam date
     */
    public static GoalResult calculate(int totalPages, int studiedBeforeToday, int studiedToday,
                                       LocalDate today, LocalDate examDate) {
        if (totalPages < 0 || studiedBeforeToday < 0 || studiedToday < 0) {
            throw new IllegalArgumentException("Page numbers cannot be negative");
        }

        int pagesStudied = studiedBeforeToday + studiedToday;
        int remainingPages = Math.max(0, totalPages - pagesStudied);
        int remainingAtStartOfToday = Math.max(0, totalPages - studiedBeforeToday);

        long daysUntilExam = ChronoUnit.DAYS.between(today, examDate);
        int studyDaysLeft = (int) Math.max(0, daysUntilExam);

        int dailyGoal;
        if (remainingAtStartOfToday == 0) {
            dailyGoal = 0;
        } else if (studyDaysLeft == 0) {
            // Exam is today or already passed: everything that is left is due now.
            dailyGoal = remainingAtStartOfToday;
        } else {
            dailyGoal = ceilDiv(remainingAtStartOfToday, studyDaysLeft);
        }
        int leftForToday = Math.max(0, dailyGoal - studiedToday);

        int progressPercent = totalPages == 0
                ? 0
                : (int) Math.min(100, Math.floor(pagesStudied * 100.0 / totalPages));

        Status status;
        if (totalPages == 0) {
            status = Status.NO_DOCUMENTS;
        } else if (remainingPages == 0) {
            status = Status.COMPLETED;
        } else if (daysUntilExam < 0) {
            status = Status.EXAM_PASSED;
        } else if (daysUntilExam == 0) {
            status = Status.EXAM_TODAY;
        } else {
            status = Status.IN_PROGRESS;
        }

        return new GoalResult(totalPages, pagesStudied, remainingPages, daysUntilExam,
                studyDaysLeft, dailyGoal, studiedToday, leftForToday, progressPercent, status);
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }

    public enum Status { NO_DOCUMENTS, IN_PROGRESS, COMPLETED, EXAM_TODAY, EXAM_PASSED }

    public record GoalResult(
            int totalPages,
            int pagesStudied,
            int remainingPages,
            long daysUntilExam,
            int studyDaysLeft,
            int dailyGoal,
            int studiedToday,
            int leftForToday,
            int progressPercent,
            Status status) {
    }
}
