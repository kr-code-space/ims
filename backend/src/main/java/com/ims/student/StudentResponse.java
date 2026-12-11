package com.ims.student;

import java.util.List;

public record StudentResponse(
        Long id,
        String studentNumber,
        String firstName,
        String lastName,
        String department,
        String year,
        String className,
        boolean active,
        String accountUsername,
        String accountEmail,
        boolean accountEnabled,
        boolean canDelete,
        List<String> deletionBlockers
) {
    public static StudentResponse from(Student student) {
        return from(student, false, List.of());
    }

    public static StudentResponse from(Student student, boolean canDelete, List<String> deletionBlockers) {
        var user = student.getUser();
        return new StudentResponse(
                student.getId(),
                student.getStudentNumber(),
                student.getFirstName(),
                student.getLastName(),
                student.getDepartment(),
                student.getYear(),
                student.getClassName(),
                student.isActive(),
                user == null ? null : user.getUsername(),
                user == null ? null : user.getEmail(),
                user != null && user.isEnabled(),
                canDelete,
                deletionBlockers == null ? List.of() : List.copyOf(deletionBlockers)
        );
    }
}
