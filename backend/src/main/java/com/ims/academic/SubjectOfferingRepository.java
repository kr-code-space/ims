package com.ims.academic;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

public interface SubjectOfferingRepository extends JpaRepository<SubjectOffering, Long> {
    boolean existsBySubjectIdAndAcademicClassId(Long subjectId, Long academicClassId);
    boolean existsByFacultyId(Long facultyId);
    List<SubjectOffering> findByFacultyIdAndActiveTrue(Long facultyId);

    @Query("SELECT DISTINCT o.faculty.id FROM SubjectOffering o WHERE o.faculty IS NOT NULL")
    Set<Long> findDistinctFacultyIds();
}
