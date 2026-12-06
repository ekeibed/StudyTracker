package com.studytracker.service;

import com.studytracker.service.GoalCalculator.GoalResult;
import com.studytracker.service.GoalCalculator.Status;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for the daily-goal rules (FR-04, FR-05, US-03). */
class GoalCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

    @Test
    @DisplayName("UT-01 US-03 AC1: 120 pages, 10 study days left -> 12 pages per day")
    void evenSplit() {
        GoalResult r = GoalCalculator.calculate(120, 0, 0, TODAY, TODAY.plusDays(10));
        assertEquals(10, r.studyDaysLeft());
        assertEquals(12, r.dailyGoal());
        assertEquals(120, r.remainingPages());
        assertEquals(Status.IN_PROGRESS, r.status());
    }

    @Test
    @DisplayName("UT-02 US-03 AC2: only 6 pages on day 1 -> next day goal is ceil(114/9) = 13")
    void recalculatesAfterFallingBehind() {
        LocalDate dayTwo = TODAY.plusDays(1);
        GoalResult r = GoalCalculator.calculate(120, 6, 0, dayTwo, TODAY.plusDays(10));
        assertEquals(9, r.studyDaysLeft());
        assertEquals(13, r.dailyGoal());
    }

    @Test
    @DisplayName("UT-03 Goal rounds up: 100 pages over 3 days -> 34")
    void roundsUp() {
        assertEquals(34, GoalCalculator.calculate(100, 0, 0, TODAY, TODAY.plusDays(3)).dailyGoal());
    }

    @Test
    @DisplayName("UT-04 Pages logged today do not move today's goal, only what is left for today")
    void todaysGoalIsStable() {
        GoalResult r = GoalCalculator.calculate(120, 0, 5, TODAY, TODAY.plusDays(10));
        assertEquals(12, r.dailyGoal());
        assertEquals(7, r.leftForToday());
        assertEquals(115, r.remainingPages());
    }

    @Test
    @DisplayName("UT-05 Boundary: exam tomorrow -> one study day, all remaining pages today")
    void examTomorrow() {
        GoalResult r = GoalCalculator.calculate(50, 10, 0, TODAY, TODAY.plusDays(1));
        assertEquals(1, r.studyDaysLeft());
        assertEquals(40, r.dailyGoal());
    }

    @Test
    @DisplayName("UT-06 Boundary: exam today -> status EXAM_TODAY, no study days left")
    void examToday() {
        GoalResult r = GoalCalculator.calculate(50, 10, 0, TODAY, TODAY);
        assertEquals(0, r.studyDaysLeft());
        assertEquals(Status.EXAM_TODAY, r.status());
        assertEquals(40, r.dailyGoal());
    }

    @Test
    @DisplayName("UT-07 Exam already passed -> status EXAM_PASSED")
    void examPassed() {
        GoalResult r = GoalCalculator.calculate(50, 10, 0, TODAY, TODAY.minusDays(2));
        assertEquals(Status.EXAM_PASSED, r.status());
        assertEquals(-2, r.daysUntilExam());
    }

    @Test
    @DisplayName("UT-08 Everything studied -> nothing left for today, 100%, COMPLETED")
    void completed() {
        GoalResult r = GoalCalculator.calculate(80, 70, 15, TODAY, TODAY.plusDays(5));
        assertEquals(0, r.remainingPages());
        assertEquals(0, r.leftForToday());
        assertEquals(100, r.progressPercent());
        assertEquals(Status.COMPLETED, r.status());
    }

    @Test
    @DisplayName("UT-09 No documents yet -> goal 0, status NO_DOCUMENTS")
    void noDocuments() {
        GoalResult r = GoalCalculator.calculate(0, 0, 0, TODAY, TODAY.plusDays(5));
        assertEquals(0, r.dailyGoal());
        assertEquals(Status.NO_DOCUMENTS, r.status());
    }

    @Test
    @DisplayName("UT-10 Invalid input: negative pages are rejected")
    void negativeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> GoalCalculator.calculate(-1, 0, 0, TODAY, TODAY.plusDays(5)));
    }
}
