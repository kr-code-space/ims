package com.ims.faculty;

import com.ims.academic.SubjectOfferingRepository;
import com.ims.audit.AuditEntryRepository;
import com.ims.dto.DeletionCheckResponse;
import com.ims.student.StudentRepository;
import com.ims.user.LinkedUserSupport;
import com.ims.user.UserEntity;
import com.ims.user.UserPermission;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class FacultyManagementService {
    private final FacultyRepository facultyRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SubjectOfferingRepository subjectOfferingRepository;
    private final AuditEntryRepository auditEntryRepository;
    private final StudentRepository studentRepository;

    public FacultyManagementService(FacultyRepository facultyRepository,
                                    UserRepository userRepository,
                                    PasswordEncoder passwordEncoder,
                                    SubjectOfferingRepository subjectOfferingRepository,
                                    AuditEntryRepository auditEntryRepository,
                                    StudentRepository studentRepository) {
        this.facultyRepository = facultyRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.subjectOfferingRepository = subjectOfferingRepository;
        this.auditEntryRepository = auditEntryRepository;
        this.studentRepository = studentRepository;
    }

    @Transactional(readOnly = true)
    public List<FacultyDtos.Response> findAll(Boolean activeFilter) {
        Sort sort = Sort.by(Sort.Direction.ASC, "employeeNumber");
        List<Faculty> list = activeFilter == null
                ? facultyRepository.findAll(sort)
                : facultyRepository.findByActive(activeFilter, sort);

        if (list.isEmpty()) {
            return List.of();
        }

        Set<Long> offeringFacultyIds = safeSet(subjectOfferingRepository.findDistinctFacultyIds());
        Set<String> auditEntityIds = safeSet(auditEntryRepository.findDistinctEntityIdsByEntityType("FACULTY"));
        Set<String> auditActors = safeSet(auditEntryRepository.findDistinctActors());

        return list.stream()
                .map(member -> {
                    Long fid = member.getId();
                    List<String> blockers = new ArrayList<>();
                    if (offeringFacultyIds.contains(fid)) {
                        blockers.add("Subject Offerings & Course Allocations");
                    }
                    if (auditEntityIds.contains(String.valueOf(fid))
                            || (member.getUser() != null && auditActors.contains(member.getUser().getUsername()))) {
                        blockers.add("Audit History");
                    }
                    return FacultyDtos.Response.from(member, blockers.isEmpty(), blockers);
                })
                .toList();
    }

    @Transactional
    public FacultyDtos.Response create(FacultyDtos.CreateRequest request) {
        String employeeNumber = request.employeeNumber().trim();
        if (facultyRepository.existsByEmployeeNumber(employeeNumber)) {
            String message = facultyRepository.findByEmployeeNumber(employeeNumber)
                    .map(existing -> existing.isActive()
                            ? "Employee number '" + employeeNumber + "' is already in use by " + existing.getFirstName() + " " + existing.getLastName() + "."
                            : "Employee number '" + employeeNumber + "' already belongs to archived faculty member " + existing.getFirstName() + " " + existing.getLastName() + ". Open the Archived tab to restore or edit this record.")
                    .orElse("Employee number is already in use");
            throw conflict(message);
        }

        String username = LinkedUserSupport.trimToNull(request.username());
        String password = LinkedUserSupport.trimToNull(request.password());
        String email = LinkedUserSupport.trimToNull(request.email());
        boolean hasAccountDetails = username != null || password != null || email != null;
        UserEntity user = null;

        if (hasAccountDetails) {
            Set<UserPermission> permissions = Boolean.TRUE.equals(request.labAccess())
                    ? Set.of(UserPermission.LAB_ACCESS)
                    : Set.of();
            user = LinkedUserSupport.createLinkedUser(
                    userRepository,
                    passwordEncoder,
                    UserRole.FACULTY,
                    permissions,
                    username,
                    password,
                    email,
                    request.firstName().trim(),
                    request.lastName().trim(),
                    true
            );
        }

        Faculty faculty = new Faculty();
        faculty.setEmployeeNumber(employeeNumber);
        faculty.setFirstName(request.firstName().trim());
        faculty.setLastName(request.lastName().trim());
        faculty.setDepartment(request.department().trim());
        faculty.setDesignation(request.designation().trim());
        faculty.setActive(true);
        faculty.setUser(user);
        Faculty saved = facultyRepository.save(faculty);
        List<String> blockers = collectDeletionBlockers(saved, null);
        return FacultyDtos.Response.from(saved, blockers.isEmpty(), blockers);
    }

    @Transactional
    public FacultyDtos.Response update(Long id, FacultyDtos.UpdateRequest request) {
        Faculty faculty = find(id);
        String employeeNumber = request.employeeNumber().trim();
        if (!faculty.getEmployeeNumber().equals(employeeNumber)
                && facultyRepository.existsByEmployeeNumberAndIdNot(employeeNumber, id)) {
            throw conflict("Employee number is already in use");
        }
        faculty.setEmployeeNumber(employeeNumber);
        faculty.setFirstName(request.firstName().trim());
        faculty.setLastName(request.lastName().trim());
        faculty.setDepartment(request.department().trim());
        faculty.setDesignation(request.designation().trim());

        String username = LinkedUserSupport.trimToNull(request.username());
        String password = LinkedUserSupport.trimToNull(request.password());
        String email = LinkedUserSupport.trimToNull(request.email());
        boolean hasAccountDetails = username != null || password != null || email != null;

        UserEntity user = faculty.getUser();
        if (user != null) {
            Set<UserPermission> nextPermissions = null;
            if (request.labAccess() != null) {
                nextPermissions = new HashSet<>(user.getPermissions());
                if (Boolean.TRUE.equals(request.labAccess())) {
                    nextPermissions.add(UserPermission.LAB_ACCESS);
                } else {
                    nextPermissions.remove(UserPermission.LAB_ACCESS);
                }
            }
            LinkedUserSupport.updateLinkedUser(
                    userRepository,
                    passwordEncoder,
                    user,
                    UserRole.FACULTY,
                    request.username(),
                    request.password(),
                    request.email(),
                    faculty.getFirstName(),
                    faculty.getLastName(),
                    nextPermissions
            );
        } else if (hasAccountDetails) {
            Set<UserPermission> permissions = Boolean.TRUE.equals(request.labAccess())
                    ? Set.of(UserPermission.LAB_ACCESS)
                    : Set.of();
            user = LinkedUserSupport.createLinkedUser(
                    userRepository,
                    passwordEncoder,
                    UserRole.FACULTY,
                    permissions,
                    username,
                    password,
                    email,
                    faculty.getFirstName(),
                    faculty.getLastName(),
                    faculty.isActive()
            );
            faculty.setUser(user);
        } else if (Boolean.TRUE.equals(request.labAccess())) {
            throw badRequest("Username, password, and email are all required to create a faculty login");
        }

        Faculty saved = facultyRepository.save(faculty);
        List<String> blockers = collectDeletionBlockers(saved, null);
        return FacultyDtos.Response.from(saved, blockers.isEmpty(), blockers);
    }

    @Transactional
    public FacultyDtos.Response updateStatus(Long id, boolean active, Boolean enableLogin, String actorUsername) {
        Faculty faculty = find(id);
        if (active) {
            if (!StringUtils.hasText(faculty.getEmployeeNumber())
                    || !StringUtils.hasText(faculty.getFirstName())
                    || !StringUtils.hasText(faculty.getLastName())) {
                throw badRequest("Faculty profile is incomplete and cannot be restored");
            }
            if (facultyRepository.existsByEmployeeNumberAndIdNot(faculty.getEmployeeNumber(), id)) {
                throw conflict("Employee number conflicts with another existing faculty member");
            }
        }

        faculty.setActive(active);
        LinkedUserSupport.syncLinkedAccountStatus(
                userRepository,
                faculty.getUser(),
                UserRole.FACULTY,
                active,
                enableLogin,
                actorUsername
        );

        Faculty saved = facultyRepository.save(faculty);
        List<String> blockers = collectDeletionBlockers(saved, actorUsername);
        return FacultyDtos.Response.from(saved, blockers.isEmpty(), blockers);
    }

    @Transactional(readOnly = true)
    public DeletionCheckResponse checkDeletion(Long id, String actorUsername) {
        Faculty faculty = find(id);
        List<String> blockers = collectDeletionBlockers(faculty, actorUsername);
        boolean canDelete = blockers.isEmpty();
        String message = canDelete
                ? "No linked subject offerings, attendance/assignment associations, or audit records found. Safe to permanently delete."
                : "Cannot permanently delete faculty member because linked records exist: "
                        + String.join(", ", blockers)
                        + ". Use Edit or Deactivate/Archive instead.";
        return new DeletionCheckResponse(
                faculty.getId(),
                faculty.getEmployeeNumber(),
                faculty.getFirstName() + " " + faculty.getLastName(),
                faculty.isActive(),
                canDelete,
                blockers,
                message
        );
    }

    @Transactional
    public void delete(Long id, String actorUsername) {
        Faculty faculty = find(id);
        List<String> blockers = collectDeletionBlockers(faculty, actorUsername);
        if (!blockers.isEmpty()) {
            throw conflict("Cannot permanently delete faculty member because linked records exist ("
                    + String.join(", ", blockers)
                    + "). Use Edit or Deactivate/Archive instead.");
        }

        UserEntity user = faculty.getUser();
        try {
            facultyRepository.delete(faculty);
            facultyRepository.flush();
            if (user != null) {
                userRepository.delete(user);
                userRepository.flush();
            }
        } catch (DataIntegrityViolationException ex) {
            throw conflict("Cannot permanently delete faculty member because related database records reference this profile. Use Edit or Deactivate/Archive instead.");
        }
    }

    private List<String> collectDeletionBlockers(Faculty faculty, String actorUsername) {
        Long id = faculty.getId();
        List<String> blockers = new ArrayList<>();
        if (id != null) {
            if (subjectOfferingRepository.existsByFacultyId(id)) {
                blockers.add("Subject Offerings & Course Allocations");
            }
            if (auditEntryRepository.existsByEntityTypeIgnoreCaseAndEntityId("FACULTY", String.valueOf(id))) {
                blockers.add("Audit History");
            }
        }

        UserEntity user = faculty.getUser();
        if (user != null) {
            if (actorUsername != null && actorUsername.equals(user.getUsername())) {
                blockers.add("Currently Signed-In Account");
            }
            if (auditEntryRepository.existsByActor(user.getUsername()) && !blockers.contains("Audit History")) {
                blockers.add("Audit History");
            }
            if (user.getId() != null && studentRepository.existsByUserIdAndIdNot(user.getId(), -1L)) {
                blockers.add("Linked Student Profile");
            }
        }
        return blockers;
    }

    private Faculty find(Long id) {
        return facultyRepository.findById(id)
                .orElseThrow(() -> notFound("Faculty not found"));
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private static <T> Set<T> safeSet(Set<T> values) {
        return values == null ? Set.of() : values;
    }
}
