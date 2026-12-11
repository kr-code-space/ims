package com.ims.fee;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface FeeRepository extends JpaRepository<FeeRecord, Long> {
    boolean existsByStudentId(Long studentId);
    List<FeeRecord> findByStudentIdOrderByDueDateAsc(Long studentId);

    @Query("SELECT DISTINCT f.student.id FROM FeeRecord f")
    Set<Long> findDistinctStudentIds();
}
