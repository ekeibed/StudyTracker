package com.studytracker.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** A PDF uploaded to a subject. Only its page count is used for planning. */
@Entity
@Table(name = "documents")
public class StudyDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @Column(name = "original_file_name", nullable = false)
    private String originalFileName;

    /** Name of the file on disk (random, so two uploads never clash). */
    @Column(name = "stored_file_name", nullable = false, unique = true)
    private String storedFileName;

    @Column(name = "page_count", nullable = false)
    private int pageCount;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt = Instant.now();

    protected StudyDocument() {
    }

    public StudyDocument(Subject subject, String originalFileName, String storedFileName,
                         int pageCount, long sizeBytes) {
        this.subject = subject;
        this.originalFileName = originalFileName;
        this.storedFileName = storedFileName;
        this.pageCount = pageCount;
        this.sizeBytes = sizeBytes;
    }

    public Long getId() { return id; }
    public Subject getSubject() { return subject; }
    public String getOriginalFileName() { return originalFileName; }
    public String getStoredFileName() { return storedFileName; }
    public int getPageCount() { return pageCount; }
    public long getSizeBytes() { return sizeBytes; }
    public Instant getUploadedAt() { return uploadedAt; }
}
