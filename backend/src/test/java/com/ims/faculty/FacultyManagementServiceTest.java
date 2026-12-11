package com.ims.faculty;

import com.ims.academic.SubjectOfferingRepository;
import com.ims.audit.AuditEntryRepository;
import com.ims.dto.DeletionCheckResponse;
import com.ims.student.StudentRepository;
import com.ims.user.UserEntity;
import com.ims.user.UserPermission;
import com.ims.user.UserRepository;
import com.ims.user.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacultyManagementServiceTest {
    private final FacultyRepository facultyRepository = mock(FacultyRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final SubjectOfferingRepository subjectOfferingRepository = mock(SubjectOfferingRepository.class);
    private final AuditEntryRepository auditEntryRepository = mock(AuditEntryRepository.class);
    private final StudentRepository studentRepository = mock(StudentRepository.class);
    private final FacultyManagementService service = new FacultyManagementService(
            facultyRepository,
            userRepository,
            passwordEncoder,
            subjectOfferingRepository,
            auditEntryRepository,
            studentRepository
    );

    @Test
    void createsFacultyRecordWithoutLogin() {
        var request = new FacultyDtos.CreateRequest(
                "EMP-001", "Ada", "Lovelace", "Computer Science", "Professor",
                null, null, null, false
        );
        when(facultyRepository.save(any(Faculty.class))).thenAnswer(invocation -> {
            Faculty faculty = invocation.getArgument(0);
            faculty.setId(1L);
            return faculty;
        });

        FacultyDtos.Response response = service.create(request);

        assertEquals("EMP-001", response.employeeNumber());
        assertNull(response.accountUsername());
        verify(facultyRepository).save(any(Faculty.class));
    }

    @Test
    void rejectsIncompleteOptionalLoginDetails() {
        var request = new FacultyDtos.CreateRequest(
                "EMP-002", "Grace", "Hopper", "Computer Science", "Lecturer",
                "grace", null, null, false
        );

        ResponseStatusException error =
                assertThrows(ResponseStatusException.class, () -> service.create(request));
        assertEquals("Username, password, and email are all required to create a faculty login",
                error.getReason());
    }

    @Test
    void updatesLinkedUserCredentialsAndPreservesBlankPasswordWithoutDuplicateAccount() {
        UserEntity existingUser = new UserEntity();
        existingUser.setId(10L);
        existingUser.setUsername("ada_old");
        existingUser.setEmail("old@college.edu");
        existingUser.setPassword("$2a$10$existinghash");
        existingUser.setRole(UserRole.FACULTY);
        existingUser.setPermissions(new HashSet<>());
        existingUser.setFirstName("Ada");
        existingUser.setLastName("Lovelace");
        existingUser.setEnabled(true);

        Faculty existingFaculty = new Faculty();
        existingFaculty.setId(1L);
        existingFaculty.setEmployeeNumber("EMP-001");
        existingFaculty.setFirstName("Ada");
        existingFaculty.setLastName("Lovelace");
        existingFaculty.setDepartment("Computer Science");
        existingFaculty.setDesignation("Professor");
        existingFaculty.setActive(true);
        existingFaculty.setUser(existingUser);

        when(facultyRepository.findById(1L)).thenReturn(Optional.of(existingFaculty));
        when(userRepository.existsByUsername("ada_new")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(facultyRepository.save(any(Faculty.class))).thenAnswer(inv -> inv.getArgument(0));

        var updateRequest = new FacultyDtos.UpdateRequest(
                "EMP-001", "Ada", "Byron", "Mathematics", "Senior Professor",
                "ada_new", "", "ada.new@college.edu", true
        );

        FacultyDtos.Response response = service.update(1L, updateRequest);

        assertSame(existingUser, existingFaculty.getUser());
        assertEquals("ada_new", response.accountUsername());
        assertEquals("ada.new@college.edu", response.accountEmail());
        assertTrue(response.labAccess());
        assertEquals("$2a$10$existinghash", existingUser.getPassword());
        assertEquals("Ada", existingUser.getFirstName());
        assertEquals("Byron", existingUser.getLastName());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void updatesPasswordAndRevokesLabAccessOnLinkedAccount() {
        UserEntity existingUser = new UserEntity();
        existingUser.setId(10L);
        existingUser.setUsername("prof_smith");
        existingUser.setEmail("smith@college.edu");
        existingUser.setPassword("$2a$10$oldhash");
        existingUser.setRole(UserRole.FACULTY);
        existingUser.setPermissions(new HashSet<>(Set.of(UserPermission.LAB_ACCESS)));
        existingUser.setFirstName("John");
        existingUser.setLastName("Smith");
        existingUser.setEnabled(true);

        Faculty existingFaculty = new Faculty();
        existingFaculty.setId(2L);
        existingFaculty.setEmployeeNumber("EMP-002");
        existingFaculty.setFirstName("John");
        existingFaculty.setLastName("Smith");
        existingFaculty.setDepartment("Physics");
        existingFaculty.setDesignation("Associate Professor");
        existingFaculty.setActive(true);
        existingFaculty.setUser(existingUser);

        when(facultyRepository.findById(2L)).thenReturn(Optional.of(existingFaculty));
        when(passwordEncoder.encode("NewPassword1234")).thenReturn("$2a$10$newhash");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(facultyRepository.save(any(Faculty.class))).thenAnswer(inv -> inv.getArgument(0));

        var updateRequest = new FacultyDtos.UpdateRequest(
                "EMP-002", "John", "Smith", "Physics", "Associate Professor",
                "prof_smith", "NewPassword1234", "smith@college.edu", false
        );

        FacultyDtos.Response response = service.update(2L, updateRequest);

        assertFalse(response.labAccess());
        assertEquals("$2a$10$newhash", existingUser.getPassword());
        verify(passwordEncoder).encode("NewPassword1234");
    }

    @Test
    void createsAndLinksAccountWhenEditingFacultyWithoutLogin() {
        Faculty existingFaculty = new Faculty();
        existingFaculty.setId(3L);
        existingFaculty.setEmployeeNumber("EMP-003");
        existingFaculty.setFirstName("Grace");
        existingFaculty.setLastName("Hopper");
        existingFaculty.setDepartment("Computer Science");
        existingFaculty.setDesignation("Professor");
        existingFaculty.setActive(true);
        existingFaculty.setUser(null);

        when(facultyRepository.findById(3L)).thenReturn(Optional.of(existingFaculty));
        when(userRepository.existsByUsername("grace_h")).thenReturn(false);
        when(passwordEncoder.encode("GracePass12345")).thenReturn("$2a$10$encoded");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity u = inv.getArgument(0);
            u.setId(25L);
            return u;
        });
        when(facultyRepository.save(any(Faculty.class))).thenAnswer(inv -> inv.getArgument(0));

        var updateRequest = new FacultyDtos.UpdateRequest(
                "EMP-003", "Grace", "Hopper", "Computer Science", "Professor",
                "grace_h", "GracePass12345", "grace@college.edu", true
        );

        FacultyDtos.Response response = service.update(3L, updateRequest);

        assertNotNull(existingFaculty.getUser());
        assertEquals("grace_h", response.accountUsername());
        assertEquals("grace@college.edu", response.accountEmail());
        assertTrue(response.labAccess());
    }

    @Test
    void rejectsGrantingLabAccessWithoutCreatingLoginWhenUnlinked() {
        Faculty existingFaculty = new Faculty();
        existingFaculty.setId(4L);
        existingFaculty.setEmployeeNumber("EMP-004");
        existingFaculty.setFirstName("Alan");
        existingFaculty.setLastName("Turing");
        existingFaculty.setDepartment("Mathematics");
        existingFaculty.setDesignation("Lecturer");
        existingFaculty.setActive(true);
        existingFaculty.setUser(null);

        when(facultyRepository.findById(4L)).thenReturn(Optional.of(existingFaculty));

        var updateRequest = new FacultyDtos.UpdateRequest(
                "EMP-004", "Alan", "Turing", "Mathematics", "Lecturer",
                null, null, null, true
        );

        ResponseStatusException error =
                assertThrows(ResponseStatusException.class, () -> service.update(4L, updateRequest));
        assertEquals("Username, password, and email are all required to create a faculty login",
                error.getReason());
    }

    @Test
    void deactivatesAndRestoresFacultyWithValidLoginConfirmation() {
        UserEntity user = new UserEntity();
        user.setId(15L);
        user.setUsername("faculty15");
        user.setEmail("faculty15@college.edu");
        user.setPassword("encoded-hash");
        user.setRole(UserRole.FACULTY);
        user.setEnabled(true);

        Faculty faculty = new Faculty();
        faculty.setId(5L);
        faculty.setEmployeeNumber("EMP-005");
        faculty.setFirstName("Marie");
        faculty.setLastName("Curie");
        faculty.setDepartment("Physics");
        faculty.setDesignation("Professor");
        faculty.setActive(true);
        faculty.setUser(user);

        when(facultyRepository.findById(5L)).thenReturn(Optional.of(faculty));
        when(facultyRepository.save(faculty)).thenReturn(faculty);

        FacultyDtos.Response archived = service.updateStatus(5L, false, false, "admin");
        assertFalse(archived.active());
        assertFalse(user.isEnabled());

        when(facultyRepository.existsByEmployeeNumberAndIdNot("EMP-005", 5L)).thenReturn(false);
        when(userRepository.existsByUsernameAndIdNot("faculty15", 15L)).thenReturn(false);

        FacultyDtos.Response restoredWithoutLogin = service.updateStatus(5L, true, false, "admin");
        assertTrue(restoredWithoutLogin.active());
        assertFalse(user.isEnabled());

        FacultyDtos.Response restoredWithLogin = service.updateStatus(5L, true, true, "admin");
        assertTrue(restoredWithLogin.active());
        assertTrue(user.isEnabled());
    }

    @Test
    void blocksDeleteWhenSubjectOfferingsOrAuditHistoryExistAndDeletesWhenSafe() {
        UserEntity user = new UserEntity();
        user.setId(16L);
        user.setUsername("faculty16");
        user.setRole(UserRole.FACULTY);

        Faculty faculty = new Faculty();
        faculty.setId(6L);
        faculty.setEmployeeNumber("EMP-006");
        faculty.setFirstName("Niels");
        faculty.setLastName("Bohr");
        faculty.setActive(false);
        faculty.setUser(user);

        when(facultyRepository.findById(6L)).thenReturn(Optional.of(faculty));
        when(subjectOfferingRepository.existsByFacultyId(6L)).thenReturn(true);

        DeletionCheckResponse check = service.checkDeletion(6L, "admin");
        assertFalse(check.canDelete());
        assertTrue(check.blockingCategories().contains("Subject Offerings & Course Allocations"));

        ResponseStatusException blocked =
                assertThrows(ResponseStatusException.class, () -> service.delete(6L, "admin"));
        assertEquals(HttpStatus.CONFLICT, blocked.getStatusCode());
        verify(facultyRepository, never()).delete(any());

        when(subjectOfferingRepository.existsByFacultyId(6L)).thenReturn(false);
        service.delete(6L, "admin");
        verify(facultyRepository).delete(faculty);
        verify(userRepository).delete(user);
    }
}
