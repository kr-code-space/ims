package com.ims.student;

import com.ims.academic.AcademicClassRepository;
import com.ims.academic.EnrolmentRepository;
import com.ims.assignment.SubmissionRepository;
import com.ims.attendance.AttendanceRecordRepository;
import com.ims.audit.AuditEntryRepository;
import com.ims.dto.DeletionCheckResponse;
import com.ims.faculty.FacultyRepository;
import com.ims.fee.FeeRepository;
import com.ims.forum.ForumCommentRepository;
import com.ims.forum.ForumPostRepository;
import com.ims.library.BookIssueRepository;
import com.ims.user.UserEntity;
import com.ims.user.UserRepository;
import com.ims.user.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentManagementServiceTest {
    @Mock
    private StudentRepository studentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AcademicClassRepository academicClassRepository;

    @Mock
    private EnrolmentRepository enrolmentRepository;

    @Mock
    private AttendanceRecordRepository attendanceRecordRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private FeeRepository feeRepository;

    @Mock
    private BookIssueRepository bookIssueRepository;

    @Mock
    private ForumPostRepository forumPostRepository;

    @Mock
    private ForumCommentRepository forumCommentRepository;

    @Mock
    private AuditEntryRepository auditEntryRepository;

    @Mock
    private FacultyRepository facultyRepository;

    @InjectMocks
    private StudentManagementService service;

    @Test
    void createsStudentAndHashesOptionalLoginPassword() {
        when(studentRepository.existsByStudentNumber("S-100")).thenReturn(false);
        when(userRepository.existsByUsername("student100")).thenReturn(false);
        when(passwordEncoder.encode("long-enough-password")).thenReturn("hashed-password");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity user = invocation.getArgument(0);
            user.setId(8L);
            return user;
        });
        when(studentRepository.save(any(Student.class))).thenAnswer(invocation -> {
            Student student = invocation.getArgument(0);
            student.setId(3L);
            return student;
        });

        StudentResponse response = service.create(new CreateStudentRequest(
                " S-100 ", "Ada", "Lovelace", "Computing", "1st year", "A",
                "student100", "long-enough-password", "ada@example.com"
        ));

        assertEquals(3L, response.id());
        assertEquals("S-100", response.studentNumber());
        assertEquals("student100", response.accountUsername());
        ArgumentCaptor<UserEntity> savedUser = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(savedUser.capture());
        assertEquals("hashed-password", savedUser.getValue().getPassword());
        verify(passwordEncoder).encode("long-enough-password");
    }

    @Test
    void rejectsPartialLoginDetailsWithoutCreatingStudent() {
        when(studentRepository.existsByStudentNumber("S-101")).thenReturn(false);

        assertThrows(ResponseStatusException.class, () -> service.create(new CreateStudentRequest(
                "S-101", "Grace", "Hopper", "Computing", "1st year", "A",
                "student101", null, null
        )));

        verify(studentRepository, never()).save(any(Student.class));
        verify(userRepository, never()).save(any(UserEntity.class));
    }

    @Test
    void updatesStudentAndLinkedLoginWhilePreservingBlankPassword() {
        UserEntity user = new UserEntity();
        user.setId(10L);
        user.setUsername("stu_old");
        user.setEmail("old@college.edu");
        user.setPassword("$2a$10$existinghash");
        user.setRole(UserRole.STUDENT);
        user.setEnabled(true);

        Student student = new Student();
        student.setId(4L);
        student.setStudentNumber("S-200");
        student.setFirstName("Ada");
        student.setLastName("Lovelace");
        student.setDepartment("CS");
        student.setYear("2nd Year");
        student.setClassName("CS-A");
        student.setActive(true);
        student.setUser(user);

        when(studentRepository.findById(4L)).thenReturn(Optional.of(student));
        when(userRepository.existsByUsernameAndIdNot("stu_new", 10L)).thenReturn(false);
        when(userRepository.save(user)).thenReturn(user);
        when(studentRepository.save(student)).thenReturn(student);

        StudentResponse response = service.update(4L, new UpdateStudentRequest(
                "S-200", "Ada", "Byron", "Computer Science", "3rd Year", "CS-B",
                "stu_new", "", "new@college.edu"
        ));

        assertEquals("stu_new", response.accountUsername());
        assertEquals("new@college.edu", response.accountEmail());
        assertEquals("$2a$10$existinghash", user.getPassword());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void createsAndLinksLoginWhenEditingStudentWithoutAccount() {
        Student student = new Student();
        student.setId(5L);
        student.setStudentNumber("S-201");
        student.setFirstName("Alan");
        student.setLastName("Turing");
        student.setDepartment("Math");
        student.setYear("1st Year");
        student.setClassName("M-A");
        student.setActive(true);
        student.setUser(null);

        when(studentRepository.findById(5L)).thenReturn(Optional.of(student));
        when(userRepository.existsByUsername("alan_t")).thenReturn(false);
        when(passwordEncoder.encode("AlanPass12345")).thenReturn("hashed-alan");
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity u = inv.getArgument(0);
            u.setId(21L);
            return u;
        });
        when(studentRepository.save(student)).thenReturn(student);

        StudentResponse response = service.update(5L, new UpdateStudentRequest(
                "S-201", "Alan", "Turing", "Math", "1st Year", "M-A",
                "alan_t", "AlanPass12345", "alan@college.edu"
        ));

        assertNotNull(student.getUser());
        assertEquals("alan_t", response.accountUsername());
        assertEquals("alan@college.edu", response.accountEmail());
    }

    @Test
    void deactivatingAndRestoringStudentSyncsLoginAndValidatesAccount() {
        UserEntity user = new UserEntity();
        user.setId(30L);
        user.setUsername("student30");
        user.setEmail("student30@college.edu");
        user.setPassword("hashed-pass");
        user.setRole(UserRole.STUDENT);
        user.setEnabled(true);

        Student student = new Student();
        student.setId(4L);
        student.setStudentNumber("S-300");
        student.setFirstName("Demo");
        student.setLastName("Student");
        student.setActive(true);
        student.setUser(user);

        when(studentRepository.findById(4L)).thenReturn(Optional.of(student));
        when(studentRepository.save(student)).thenReturn(student);

        StudentResponse archived = service.updateStatus(4L, false, false, "admin");
        assertFalse(archived.active());
        assertFalse(user.isEnabled());

        when(studentRepository.existsByStudentNumberAndIdNot("S-300", 4L)).thenReturn(false);
        when(userRepository.existsByUsernameAndIdNot("student30", 30L)).thenReturn(false);

        StudentResponse restored = service.updateStatus(4L, true, true, "admin");
        assertTrue(restored.active());
        assertTrue(user.isEnabled());
    }

    @Test
    void blocksDeleteWhenLinkedRecordsExistAndDeletesWhenClean() {
        UserEntity user = new UserEntity();
        user.setId(40L);
        user.setUsername("student40");
        user.setRole(UserRole.STUDENT);

        Student student = new Student();
        student.setId(9L);
        student.setStudentNumber("S-400");
        student.setFirstName("Clean");
        student.setLastName("Check");
        student.setActive(false);
        student.setUser(user);

        when(studentRepository.findById(9L)).thenReturn(Optional.of(student));
        when(attendanceRecordRepository.existsByStudentId(9L)).thenReturn(true);
        when(feeRepository.existsByStudentId(9L)).thenReturn(true);

        DeletionCheckResponse check = service.checkDeletion(9L, "admin");
        assertFalse(check.canDelete());
        assertTrue(check.blockingCategories().contains("Attendance History"));
        assertTrue(check.blockingCategories().contains("Fee & Financial Records"));

        ResponseStatusException conflict =
                assertThrows(ResponseStatusException.class, () -> service.delete(9L, "admin"));
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        verify(studentRepository, never()).delete(any());

        when(attendanceRecordRepository.existsByStudentId(9L)).thenReturn(false);
        when(feeRepository.existsByStudentId(9L)).thenReturn(false);

        service.delete(9L, "admin");
        verify(studentRepository).delete(student);
        verify(userRepository).delete(user);
    }
}
