package com.ims.faculty;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FacultyRepository extends JpaRepository<Faculty, Long> {
    boolean existsByEmployeeNumber(String employeeNumber);
    boolean existsByEmployeeNumberAndIdNot(String employeeNumber, Long id);
    boolean existsByUserIdAndIdNot(Long userId, Long id);
    Optional<Faculty> findByEmployeeNumber(String employeeNumber);
    Optional<Faculty> findByUserUsername(String username);
    List<Faculty> findByActive(boolean active, Sort sort);
}
