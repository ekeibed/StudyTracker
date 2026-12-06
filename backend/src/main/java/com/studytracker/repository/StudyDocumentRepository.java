package com.studytracker.repository;

import com.studytracker.entity.StudyDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudyDocumentRepository extends JpaRepository<StudyDocument, Long> {

    Optional<StudyDocument> findByIdAndSubjectId(Long id, Long subjectId);
}
