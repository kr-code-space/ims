package com.ims.forum;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface ForumPostRepository extends JpaRepository<ForumPost, Long> {
    boolean existsByStudentId(Long studentId);
    List<ForumPost> findByAcademicClassIdOrderByCreatedAtDesc(Long academicClassId);

    @Query("SELECT DISTINCT p.student.id FROM ForumPost p")
    Set<Long> findDistinctStudentIds();
}
