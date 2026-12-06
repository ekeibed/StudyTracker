package com.studytracker.service;

import com.studytracker.dto.SubjectDtos.*;
import com.studytracker.entity.StudyDocument;
import com.studytracker.entity.StudyLog;
import com.studytracker.entity.Subject;
import com.studytracker.entity.User;
import com.studytracker.exception.ApiException;
import com.studytracker.repository.StudyDocumentRepository;
import com.studytracker.repository.StudyLogRepository;
import com.studytracker.repository.SubjectRepository;
import com.studytracker.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Subjects, their documents and study logs (FR-02, FR-03, FR-05, FR-06).
 * Every method takes the logged-in user's id and only touches that user's data (NFR-02).
 */
@Service
public class SubjectService {

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F'};

    private final SubjectRepository subjects;
    private final StudyDocumentRepository documents;
    private final StudyLogRepository logs;
    private final UserRepository users;
    private final PdfPageCounter pageCounter;
    private final FileStorageService storage;
    private final Clock clock;

    public SubjectService(SubjectRepository subjects, StudyDocumentRepository documents,
                          StudyLogRepository logs, UserRepository users, PdfPageCounter pageCounter,
                          FileStorageService storage, Clock clock) {
        this.subjects = subjects;
        this.documents = documents;
        this.logs = logs;
        this.users = users;
        this.pageCounter = pageCounter;
        this.storage = storage;
        this.clock = clock;
    }

    // ---------------- Subjects (FR-02) ----------------

    @Transactional(readOnly = true)
    public List<SubjectSummary> listSubjects(Long userId) {
        LocalDate today = LocalDate.now(clock);
        return subjects.findByOwnerIdOrderByExamDateAsc(userId).stream()
                .map(s -> new SubjectSummary(s.getId(), s.getName(), s.getExamDate(),
                        s.getDocuments().size(), goalFor(s, today)))
                .toList();
    }

    @Transactional(readOnly = true)
    public SubjectDetail getSubject(Long userId, Long subjectId) {
        return toDetail(findOwned(userId, subjectId));
    }

    @Transactional
    public SubjectDetail createSubject(Long userId, SubjectRequest request) {
        User owner = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please log in"));
        Subject subject = subjects.save(new Subject(request.name().trim(), request.examDate(), owner));
        return toDetail(subject);
    }

    @Transactional
    public SubjectDetail updateSubject(Long userId, Long subjectId, SubjectRequest request) {
        Subject subject = findOwned(userId, subjectId);
        subject.setName(request.name().trim());
        subject.setExamDate(request.examDate());
        return toDetail(subject);
    }

    @Transactional
    public void deleteSubject(Long userId, Long subjectId) {
        Subject subject = findOwned(userId, subjectId);
        List<String> files = subject.getDocuments().stream().map(StudyDocument::getStoredFileName).toList();
        subjects.delete(subject);
        files.forEach(storage::delete);
    }

    // ---------------- Documents (FR-03) ----------------

    @Transactional
    public DocumentResponse uploadDocument(Long userId, Long subjectId, MultipartFile file) {
        Subject subject = findOwned(userId, subjectId);
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Please choose a file to upload");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw ApiException.badRequest("The file could not be read");
        }
        String originalName = file.getOriginalFilename() == null ? "document.pdf" : file.getOriginalFilename();
        if (!originalName.toLowerCase(Locale.ROOT).endsWith(".pdf") || !startsWithPdfMagic(bytes)) {
            throw ApiException.badRequest("Only PDF files are supported");
        }

        int pages = pageCounter.countPages(bytes);
        String storedName = storage.store(bytes);
        StudyDocument document = documents.save(
                new StudyDocument(subject, originalName, storedName, pages, bytes.length));
        subject.getDocuments().add(document);
        return toResponse(document);
    }

    @Transactional
    public void deleteDocument(Long userId, Long subjectId, Long documentId) {
        Subject subject = findOwned(userId, subjectId);
        StudyDocument document = documents.findByIdAndSubjectId(documentId, subject.getId())
                .orElseThrow(() -> ApiException.notFound("Document not found"));
        subject.getDocuments().remove(document);
        storage.delete(document.getStoredFileName());
    }

    // ---------------- Study logs (FR-05) ----------------

    @Transactional
    public SubjectDetail addLog(Long userId, Long subjectId, StudyLogRequest request) {
        Subject subject = findOwned(userId, subjectId);
        LocalDate today = LocalDate.now(clock);
        LocalDate date = request.studyDate() == null ? today : request.studyDate();
        if (date.isAfter(today)) {
            throw ApiException.badRequest("You cannot record study for a future date");
        }
        StudyLog log = logs.save(new StudyLog(subject, date, request.pagesStudied()));
        subject.getLogs().add(log);
        return toDetail(subject);
    }

    @Transactional
    public SubjectDetail deleteLog(Long userId, Long subjectId, Long logId) {
        Subject subject = findOwned(userId, subjectId);
        StudyLog log = logs.findByIdAndSubjectId(logId, subject.getId())
                .orElseThrow(() -> ApiException.notFound("Study record not found"));
        subject.getLogs().remove(log);
        return toDetail(subject);
    }

    // ---------------- Helpers ----------------

    /** A subject that does not exist and a subject of another user look the same: 404. */
    private Subject findOwned(Long userId, Long subjectId) {
        return subjects.findByIdAndOwnerId(subjectId, userId)
                .orElseThrow(() -> ApiException.notFound("Subject not found"));
    }

    /** Applies the FR-04 rules to a subject's documents and logs. */
    private GoalCalculator.GoalResult goalFor(Subject subject, LocalDate today) {
        int totalPages = subject.getDocuments().stream().mapToInt(StudyDocument::getPageCount).sum();
        int before = subject.getLogs().stream()
                .filter(l -> l.getStudyDate().isBefore(today))
                .mapToInt(StudyLog::getPagesStudied).sum();
        int todayPages = subject.getLogs().stream()
                .filter(l -> l.getStudyDate().isEqual(today))
                .mapToInt(StudyLog::getPagesStudied).sum();
        return GoalCalculator.calculate(totalPages, before, todayPages, today, subject.getExamDate());
    }

    private SubjectDetail toDetail(Subject s) {
        LocalDate today = LocalDate.now(clock);
        return new SubjectDetail(s.getId(), s.getName(), s.getExamDate(), goalFor(s, today),
                s.getDocuments().stream().map(SubjectService::toResponse).toList(),
                s.getLogs().stream()
                        .map(l -> new StudyLogResponse(l.getId(), l.getStudyDate(), l.getPagesStudied()))
                        .toList());
    }

    private static DocumentResponse toResponse(StudyDocument d) {
        return new DocumentResponse(d.getId(), d.getOriginalFileName(), d.getPageCount(),
                d.getSizeBytes(), d.getUploadedAt());
    }

    private static boolean startsWithPdfMagic(byte[] bytes) {
        if (bytes.length < PDF_MAGIC.length) {
            return false;
        }
        for (int i = 0; i < PDF_MAGIC.length; i++) {
            if (bytes[i] != PDF_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }
}
