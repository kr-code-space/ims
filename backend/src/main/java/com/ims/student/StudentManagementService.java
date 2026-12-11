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
import com.ims.user.LinkedUserSupport;
import com.ims.user.UserEntity;
import com.ims.user.UserRepository;
import com.ims.user.UserRole;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class StudentManagementService {
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AcademicClassRepository academicClassRepository;
    private final EnrolmentRepository enrolmentRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final SubmissionRepository submissionRepository;
    private final FeeRepository feeRepository;
    private final BookIssueRepository bookIssueRepository;
    private final ForumPostRepository forumPostRepository;
    private final ForumCommentRepository forumCommentRepository;
    private final AuditEntryRepository auditEntryRepository;
    private final FacultyRepository facultyRepository;

    public StudentManagementService(
            StudentRepository studentRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AcademicClassRepository academicClassRepository,
            EnrolmentRepository enrolmentRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            SubmissionRepository submissionRepository,
            FeeRepository feeRepository,
            BookIssueRepository bookIssueRepository,
            ForumPostRepository forumPostRepository,
            ForumCommentRepository forumCommentRepository,
            AuditEntryRepository auditEntryRepository,
            FacultyRepository facultyRepository
    ) {
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.academicClassRepository = academicClassRepository;
        this.enrolmentRepository = enrolmentRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.submissionRepository = submissionRepository;
        this.feeRepository = feeRepository;
        this.bookIssueRepository = bookIssueRepository;
        this.forumPostRepository = forumPostRepository;
        this.forumCommentRepository = forumCommentRepository;
        this.auditEntryRepository = auditEntryRepository;
        this.facultyRepository = facultyRepository;
    }

    @Transactional(readOnly = true)
    public List<StudentResponse> findAll(Boolean activeFilter) {
        Sort sort = Sort.by(Sort.Direction.ASC, "studentNumber");
        List<Student> students = activeFilter == null
                ? studentRepository.findAll(sort)
                : studentRepository.findByActive(activeFilter, sort);

        if (students.isEmpty()) {
            return List.of();
        }

        Set<Long> crStudentIds = safeSet(academicClassRepository.findDistinctCrStudentIds());
        Set<Long> enrolmentStudentIds = safeSet(enrolmentRepository.findDistinctStudentIds());
        Set<Long> attendanceStudentIds = safeSet(attendanceRecordRepository.findDistinctStudentIds());
        Set<Long> submissionStudentIds = safeSet(submissionRepository.findDistinctStudentIds());
        Set<Long> feeStudentIds = safeSet(feeRepository.findDistinctStudentIds());
        Set<Long> bookIssueStudentIds = safeSet(bookIssueRepository.findDistinctStudentIds());
        Set<Long> forumPostStudentIds = safeSet(forumPostRepository.findDistinctStudentIds());
        Set<Long> forumCommentStudentIds = safeSet(forumCommentRepository.findDistinctStudentIds());
        Set<String> auditEntityIds = safeSet(auditEntryRepository.findDistinctEntityIdsByEntityType("STUDENT"));
        Set<String> auditActors = safeSet(auditEntryRepository.findDistinctActors());

        return students.stream()
                .map(student -> {
                    Long sid = student.getId();
                    List<String> blockers = new ArrayList<>();
                    if (crStudentIds.contains(sid)) blockers.add("Class Representative Assignments");
                    if (enrolmentStudentIds.contains(sid)) blockers.add("Class Enrolments");
                    if (attendanceStudentIds.contains(sid)) blockers.add("Attendance History");
                    if (submissionStudentIds.contains(sid)) blockers.add("Assignment Submissions & Marks");
                    if (feeStudentIds.contains(sid)) blockers.add("Fee & Financial Records");
                    if (bookIssueStudentIds.contains(sid)) blockers.add("Library Circulation History");
                    if (forumPostStudentIds.contains(sid) || forumCommentStudentIds.contains(sid)) {
                        blockers.add("Forum Activity");
                    }
                    if (auditEntityIds.contains(String.valueOf(sid))
                            || (student.getUser() != null && auditActors.contains(student.getUser().getUsername()))) {
                        blockers.add("Audit History");
                    }
                    return StudentResponse.from(student, blockers.isEmpty(), blockers);
                })
                .toList();
    }

    @Transactional
    public StudentResponse create(CreateStudentRequest request) {
        String studentNumber = request.studentNumber().trim();
        if (studentRepository.existsByStudentNumber(studentNumber)) {
            String message = studentRepository.findByStudentNumber(studentNumber)
                    .map(existing -> existing.isActive()
                            ? "Student number '" + studentNumber + "' is already in use by " + existing.getFirstName() + " " + existing.getLastName() + "."
                            : "Student number '" + studentNumber + "' already belongs to archived student " + existing.getFirstName() + " " + existing.getLastName() + ". Open the Archived tab to restore or edit this record.")
                    .orElse("Student number is already in use");
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }

        String username = LinkedUserSupport.trimToNull(request.username());
        String password = LinkedUserSupport.trimToNull(request.password());
        String email = LinkedUserSupport.trimToNull(request.email());
        boolean hasAccountDetails = username != null || password != null || email != null;
        UserEntity user = null;

        if (hasAccountDetails) {
            user = LinkedUserSupport.createLinkedUser(
                    userRepository,
                    passwordEncoder,
                    UserRole.STUDENT,
                    Set.of(),
                    username,
                    password,
                    email,
                    request.firstName().trim(),
                    request.lastName().trim(),
                    true
            );
        }

        Student student = new Student();
        student.setStudentNumber(studentNumber);
        student.setFirstName(request.firstName().trim());
        student.setLastName(request.lastName().trim());
        student.setDepartment(request.department().trim());
        student.setYear(request.year().trim());
        student.setClassName(request.className().trim());
        student.setActive(true);
        student.setUser(user);
        Student saved = studentRepository.save(student);
        List<String> blockers = collectDeletionBlockers(saved, null);
        return StudentResponse.from(saved, blockers.isEmpty(), blockers);
    }

    @Transactional
    public StudentResponse update(Long id, UpdateStudentRequest request) {
        Student student = findStudent(id);
        String studentNumber = request.studentNumber().trim();
        if (!student.getStudentNumber().equals(studentNumber)
                && studentRepository.existsByStudentNumberAndIdNot(studentNumber, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student number is already in use");
        }

        student.setStudentNumber(studentNumber);
        student.setFirstName(request.firstName().trim());
        student.setLastName(request.lastName().trim());
        student.setDepartment(request.department().trim());
        student.setYear(request.year().trim());
        student.setClassName(request.className().trim());

        String username = LinkedUserSupport.trimToNull(request.username());
        String password = LinkedUserSupport.trimToNull(request.password());
        String email = LinkedUserSupport.trimToNull(request.email());
        boolean hasAccountDetails = username != null || password != null || email != null;

        UserEntity user = student.getUser();
        if (user != null) {
            LinkedUserSupport.updateLinkedUser(
                    userRepository,
                    passwordEncoder,
                    user,
                    UserRole.STUDENT,
                    request.username(),
                    request.password(),
                    request.email(),
                    student.getFirstName(),
                    student.getLastName(),
                    null
            );
        } else if (hasAccountDetails) {
            user = LinkedUserSupport.createLinkedUser(
                    userRepository,
                    passwordEncoder,
                    UserRole.STUDENT,
                    Set.of(),
                    username,
                    password,
                    email,
                    student.getFirstName(),
                    student.getLastName(),
                    student.isActive()
            );
            student.setUser(user);
        }

        Student saved = studentRepository.save(student);
        List<String> blockers = collectDeletionBlockers(saved, null);
        return StudentResponse.from(saved, blockers.isEmpty(), blockers);
    }

    @Transactional
    public StudentResponse updateStatus(Long id, boolean active, Boolean enableLogin, String actorUsername) {
        Student student = findStudent(id);
        if (active) {
            if (!StringUtils.hasText(student.getStudentNumber())
                    || !StringUtils.hasText(student.getFirstName())
                    || !StringUtils.hasText(student.getLastName())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student profile is incomplete and cannot be restored");
            }
            if (studentRepository.existsByStudentNumberAndIdNot(student.getStudentNumber(), id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Student number conflicts with another existing student");
            }
        }

        student.setActive(active);
        LinkedUserSupport.syncLinkedAccountStatus(
                userRepository,
                student.getUser(),
                UserRole.STUDENT,
                active,
                enableLogin,
                actorUsername
        );

        Student saved = studentRepository.save(student);
        List<String> blockers = collectDeletionBlockers(saved, actorUsername);
        return StudentResponse.from(saved, blockers.isEmpty(), blockers);
    }

    @Transactional(readOnly = true)
    public DeletionCheckResponse checkDeletion(Long id, String actorUsername) {
        Student student = findStudent(id);
        List<String> blockers = collectDeletionBlockers(student, actorUsername);
        boolean canDelete = blockers.isEmpty();
        String message = canDelete
                ? "No linked academic, financial, attendance, library, forum, or audit records found. Safe to permanently delete."
                : "Cannot permanently delete student because linked records exist: "
                        + String.join(", ", blockers)
                        + ". Use Edit or Deactivate/Archive instead.";
        return new DeletionCheckResponse(
                student.getId(),
                student.getStudentNumber(),
                student.getFirstName() + " " + student.getLastName(),
                student.isActive(),
                canDelete,
                blockers,
                message
        );
    }

    @Transactional
    public void delete(Long id, String actorUsername) {
        Student student = findStudent(id);
        List<String> blockers = collectDeletionBlockers(student, actorUsername);
        if (!blockers.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot permanently delete student because linked records exist ("
                            + String.join(", ", blockers)
                            + "). Use Edit or Deactivate/Archive instead."
            );
        }

        UserEntity user = student.getUser();
        try {
            studentRepository.delete(student);
            studentRepository.flush();
            if (user != null) {
                userRepository.delete(user);
                userRepository.flush();
            }
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot permanently delete student because related database records reference this profile. Use Edit or Deactivate/Archive instead."
            );
        }
    }

    private List<String> collectDeletionBlockers(Student student, String actorUsername) {
        Long id = student.getId();
        List<String> blockers = new ArrayList<>();
        if (id != null) {
            if (academicClassRepository.existsByCrStudentId(id)) blockers.add("Class Representative Assignments");
            if (enrolmentRepository.existsByStudentId(id)) blockers.add("Class Enrolments");
            if (attendanceRecordRepository.existsByStudentId(id)) blockers.add("Attendance History");
            if (submissionRepository.existsByStudentId(id)) blockers.add("Assignment Submissions & Marks");
            if (feeRepository.existsByStudentId(id)) blockers.add("Fee & Financial Records");
            if (bookIssueRepository.existsByStudentId(id)) blockers.add("Library Circulation History");
            if (forumPostRepository.existsByStudentId(id) || forumCommentRepository.existsByStudentId(id)) {
                blockers.add("Forum Activity");
            }
            if (auditEntryRepository.existsByEntityTypeIgnoreCaseAndEntityId("STUDENT", String.valueOf(id))) {
                blockers.add("Audit History");
            }
        }

        UserEntity user = student.getUser();
        if (user != null) {
            if (actorUsername != null && actorUsername.equals(user.getUsername())) {
                blockers.add("Currently Signed-In Account");
            }
            if (auditEntryRepository.existsByActor(user.getUsername()) && !blockers.contains("Audit History")) {
                blockers.add("Audit History");
            }
            if (user.getId() != null && facultyRepository.existsByUserIdAndIdNot(user.getId(), -1L)) {
                blockers.add("Linked Faculty Profile");
            }
        }
        return blockers;
    }

    private Student findStudent(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private static <T> Set<T> safeSet(Set<T> values) {
        return values == null ? Set.of() : values;
    }
}
