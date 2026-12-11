package com.ims.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ims.academic.AcademicDtos;
import com.ims.academic.AcademicManagementService;
import com.ims.faculty.FacultyDtos;
import com.ims.faculty.FacultyManagementService;
import com.ims.fee.FeeDtos;
import com.ims.fee.FeeManagementService;
import com.ims.student.StudentManagementService;
import com.ims.student.StudentResponse;
import com.ims.user.CreatedUserResponse;
import com.ims.user.UserPermission;
import com.ims.user.UserProvisioningService;
import com.ims.user.UserRole;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminAssistantContextServiceTest {

    @Test
    void aggregatesInstitutionalSummaryWithoutLeakingPii() {
        AcademicManagementService academicService = mock(AcademicManagementService.class);
        StudentManagementService studentService = mock(StudentManagementService.class);
        FacultyManagementService facultyService = mock(FacultyManagementService.class);
        FeeManagementService feeService = mock(FeeManagementService.class);
        UserProvisioningService userService = mock(UserProvisioningService.class);

        when(academicService.overview()).thenReturn(new AcademicDtos.AcademicOverview(
                List.of(new AcademicDtos.DepartmentResponse(1L, "CSE", "Computer Science", true)),
                List.of(new AcademicDtos.TermResponse(1L, "Fall 2026", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 12, 15), true)),
                List.of(new AcademicDtos.ClassResponse(1L, "CSE-A", "CSE Section A", 1L, "Computer Science", 1L, "Fall 2026", null, null, true)),
                List.of(new AcademicDtos.SubjectResponse(1L, "CS301", "Algorithms", "Computer Science", 4, "Sem 5")),
                List.of(new AcademicDtos.EnrolmentResponse(1L, 10L, "Private Student Name", 1L, "CSE Section A", true)),
                List.of(new AcademicDtos.OfferingResponse(1L, 1L, "Algorithms", 1L, "CSE Section A", null, null, true))
        ));

        when(studentService.findAll(null)).thenReturn(List.of(
                new StudentResponse(10L, "ROLL-999", "PrivateFirst", "PrivateLast", "Computer Science", "3rd Year", "CSE Section A", true, "priv_stu", "priv_stu@secret.edu", true, false, List.of()),
                new StudentResponse(11L, "ROLL-998", "ArchivedFirst", "ArchivedLast", "Computer Science", "2nd Year", "CSE Section B", false, null, null, false, true, List.of())
        ));

        when(facultyService.findAll(null)).thenReturn(List.of(
                new FacultyDtos.Response(20L, "EMP-777", "FacultyFirst", "FacultyLast", "Computer Science", "Professor", true, "priv_fac", "priv_fac@secret.edu", true, true, false, List.of())
        ));

        when(feeService.findAll()).thenReturn(List.of(
                new FeeDtos.Response(1L, 10L, "PrivateFirst PrivateLast", "Tuition Fee", new BigDecimal("50000"), new BigDecimal("20000"), "PARTIAL", LocalDate.now().minusDays(5))
        ));

        when(userService.findAll()).thenReturn(List.of(
                new CreatedUserResponse(1L, "secret_admin", UserRole.ADMIN, Set.of(), true, "Admin", "One", "admin@secret.edu"),
                new CreatedUserResponse(2L, "priv_fac", UserRole.FACULTY, Set.of(UserPermission.LAB_ACCESS), true, "FacultyFirst", "FacultyLast", "priv_fac@secret.edu")
        ));

        AdminAssistantContextService contextService = new AdminAssistantContextService(
                academicService, studentService, facultyService, feeService, userService, new ObjectMapper()
        );

        AdminAssistantContextService.ContextPayload payload = contextService.buildContextPayload();
        String json = payload.serializedSnapshot();

        assertTrue(json.contains("\"unallocatedOfferingsCount\":1"));
        assertTrue(json.contains("Algorithms"));
        assertTrue(json.contains("CSE Section A"));
        assertTrue(json.contains("\"overdueUnpaidInvoices\":1"));
        assertTrue(json.contains("\"overdueOutstanding\":30000"));
        assertTrue(json.contains("\"activeWithLabAccess\":1"));

        // Verify no personal names, IDs, usernames, or emails leak into context
        assertFalse(json.contains("PrivateFirst"));
        assertFalse(json.contains("PrivateLast"));
        assertFalse(json.contains("FacultyFirst"));
        assertFalse(json.contains("ROLL-999"));
        assertFalse(json.contains("EMP-777"));
        assertFalse(json.contains("priv_stu"));
        assertFalse(json.contains("priv_fac"));
        assertFalse(json.contains("secret.edu"));
        assertFalse(json.contains("secret_admin"));
    }
}
