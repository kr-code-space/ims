package com.ims.academic;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface EnrolmentRepository extends JpaRepository<Enrolment, Long> {
    boolean existsByStudentIdAndAcademicClassId(Long studentId, Long academicClassId);
    boolean existsByStudentId(Long studentId);
    List<Enrolment> findByAcademicClassIdAndActiveTrue(Long academicClassId);
    List<Enrolment> findByStudentIdAndActiveTrue(Long studentId);

    @Query("SELECT DISTINCT e.student.id FROM Enrolment e")
    Set<Long> findDistinctStudentIds();
}
