package com.ims.forum;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface ForumCommentRepository extends JpaRepository<ForumComment, Long> {
    boolean existsByStudentId(Long studentId);
    List<ForumComment> findByPostIdOrderByCreatedAtAsc(Long postId);

    @Query("SELECT DISTINCT c.student.id FROM ForumComment c")
    Set<Long> findDistinctStudentIds();
}
