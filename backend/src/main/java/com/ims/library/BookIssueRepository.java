package com.ims.library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

public interface BookIssueRepository extends JpaRepository<BookIssue, Long> {
    boolean existsByStudentId(Long studentId);

    @Query("SELECT DISTINCT b.student.id FROM BookIssue b")
    Set<Long> findDistinctStudentIds();
}
