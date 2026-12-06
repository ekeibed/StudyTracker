package com.studytracker.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

/** How many pages of a subject the student studied on one day. */
@Entity
@Table(name = "study_logs")
public class StudyLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @Column(name = "study_date", nullable = false)
    private LocalDate studyDate;

    @Column(name = "pages_studied", nullable = false)
    private int pagesStudied;

    protected StudyLog() {
    }

    public StudyLog(Subject subject, LocalDate studyDate, int pagesStudied) {
        this.subject = subject;
        this.studyDate = studyDate;
        this.pagesStudied = pagesStudied;
    }

    public Long getId() { return id; }
    public Subject getSubject() { return subject; }
    public LocalDate getStudyDate() { return studyDate; }
    public int getPagesStudied() { return pagesStudied; }
}
