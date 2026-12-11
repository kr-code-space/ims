package com.ims.student;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    boolean existsByStudentNumber(String studentNumber);
    boolean existsByStudentNumberAndIdNot(String studentNumber, Long id);
    boolean existsByUserIdAndIdNot(Long userId, Long id);
    Optional<Student> findByStudentNumber(String studentNumber);
    Optional<Student> findByUserUsername(String username);
    List<Student> findByActive(boolean active, Sort sort);
}
