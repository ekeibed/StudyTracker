package com.studytracker.controller;

import com.studytracker.dto.SubjectDtos.*;
import com.studytracker.service.SubjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** All endpoints act only on the logged-in student's own subjects. */
@RestController
@RequestMapping("/api/subjects")
public class SubjectController {

    private final SubjectService subjectService;

    public SubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    /** Dashboard data: every subject with its progress and today's goal (FR-06). */
    @GetMapping
    public List<SubjectSummary> list(@AuthenticationPrincipal Long userId) {
        return subjectService.listSubjects(userId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectDetail create(@AuthenticationPrincipal Long userId,
                                @Valid @RequestBody SubjectRequest request) {
        return subjectService.createSubject(userId, request);
    }

    @GetMapping("/{id}")
    public SubjectDetail get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return subjectService.getSubject(userId, id);
    }

    @PutMapping("/{id}")
    public SubjectDetail update(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                @Valid @RequestBody SubjectRequest request) {
        return subjectService.updateSubject(userId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        subjectService.deleteSubject(userId, id);
    }

    /** Upload a PDF; its pages are counted automatically (FR-03). */
    @PostMapping(path = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse upload(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                   @RequestParam("file") MultipartFile file) {
        return subjectService.uploadDocument(userId, id, file);
    }

    @DeleteMapping("/{id}/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                               @PathVariable Long documentId) {
        subjectService.deleteDocument(userId, id, documentId);
    }

    /** Record pages studied; the goal is recalculated in the response (FR-05). */
    @PostMapping("/{id}/logs")
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectDetail addLog(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                @Valid @RequestBody StudyLogRequest request) {
        return subjectService.addLog(userId, id, request);
    }

    @DeleteMapping("/{id}/logs/{logId}")
    public SubjectDetail deleteLog(@AuthenticationPrincipal Long userId, @PathVariable Long id,
                                   @PathVariable Long logId) {
        return subjectService.deleteLog(userId, id, logId);
    }
}
