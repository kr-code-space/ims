package com.ims.attendance;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {
    boolean existsByStudentId(Long studentId);
    List<AttendanceRecord> findByStudentIdOrderByDateDesc(Long studentId);
    List<AttendanceRecord> findByAcademicClassIdAndSubjectIdAndDate(Long academicClassId, Long subjectId, LocalDate date);

    @Query("SELECT DISTINCT a.student.id FROM AttendanceRecord a")
    Set<Long> findDistinctStudentIds();
}
