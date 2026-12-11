package com.ims.student;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateStudentRequest(
        @NotBlank @Size(max = 100) String studentNumber,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 150) String department,
        @NotBlank @Size(max = 50) String year,
        @NotBlank @Size(max = 100) String className,
        @Size(max = 255) String username,
        @Size(max = 72) String password,
        @Email @Size(max = 255) String email
) {
    public UpdateStudentRequest(String studentNumber, String firstName, String lastName,
                                String department, String year, String className) {
        this(studentNumber, firstName, lastName, department, year, className, null, null, null);
    }
}
