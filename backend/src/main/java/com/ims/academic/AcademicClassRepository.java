package com.ims.academic;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

public interface AcademicClassRepository extends JpaRepository<AcademicClass, Long> {
    boolean existsByCode(String code);
    boolean existsByCrStudentId(Long studentId);

    @Query("SELECT DISTINCT c.crStudent.id FROM AcademicClass c WHERE c.crStudent IS NOT NULL")
    Set<Long> findDistinctCrStudentIds();
}
