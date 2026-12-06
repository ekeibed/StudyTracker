package com.studytracker.repository;

import com.studytracker.entity.Subject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    List<Subject> findByOwnerIdOrderByExamDateAsc(Long ownerId);

    /** Returns the subject only if it belongs to this user (NFR-02). */
    Optional<Subject> findByIdAndOwnerId(Long id, Long ownerId);
}
