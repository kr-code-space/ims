package com.ims.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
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
import com.ims.user.UserProvisioningService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Assembles read-only, PII-free institutional summary context strictly via existing Admin @Service beans.
 */
@Service
public class AdminAssistantContextService {

    public static final List<String> DATA_SOURCES = List.of(
            "Academic Structure",
            "Student & Faculty Summary",
            "Fee Ledger",
            "User & Role Summary"
    );

    private static final String GROUNDED_SYSTEM_INSTRUCTION = """
            You are "Your Assistant", the administrative operations assistant inside the Institute Management System (IMS).
            Answer the Admin's question strictly and faithfully using ONLY the JSON data in INSTITUTIONAL_SNAPSHOT.

            Rules:
            1. Never invent, estimate, or extrapolate counts, names, dates, or monetary amounts not explicitly present in INSTITUTIONAL_SNAPSHOT.
            2. Do NOT claim access to records outside this snapshot. If the user asks about individual student/faculty profiles, personal emails/usernames/passwords, attendance records, assignment marks/submissions, library books/loans, campus facilities/staff, forum discussions, or creating/editing/deleting data, clearly state that this assistant only has read-only aggregated Admin summaries (Academic Structure, Student & Faculty counts, Fee Ledger totals, and User Role counts) and cannot inspect those details or modify records.
            3. Format currency totals in Indian Rupees (₹).
            4. Keep responses concise, structured, and factual. Cite exact numbers or unallocated class/subject names from the snapshot when helpful.
            """;

    private final AcademicManagementService academicService;
    private final StudentManagementService studentService;
    private final FacultyManagementService facultyService;
    private final FeeManagementService feeService;
    private final UserProvisioningService userService;
    private final ObjectMapper objectMapper;

    @Autowired
    public AdminAssistantContextService(
            AcademicManagementService academicService,
            StudentManagementService studentService,
            FacultyManagementService facultyService,
            FeeManagementService feeService,
            UserProvisioningService userService,
            ObjectMapper objectMapper
    ) {
        this.academicService = academicService;
        this.studentService = studentService;
        this.facultyService = facultyService;
        this.feeService = feeService;
        this.userService = userService;
        this.objectMapper = objectMapper;
    }

    public String getSystemInstruction() {
        return GROUNDED_SYSTEM_INSTRUCTION;
    }

    @Transactional(readOnly = true)
    public ContextPayload buildContextPayload() {
        LocalDate today = LocalDate.now();
        AcademicDtos.AcademicOverview academic = academicService.overview();
        List<StudentResponse> students = safeList(studentService.findAll(null));
        List<FacultyDtos.Response> faculty = safeList(facultyService.findAll(null));
        List<FeeDtos.Response> fees = safeList(feeService.findAll());
        List<CreatedUserResponse> users = safeList(userService.findAll());

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("snapshotDate", today.toString());
        snapshot.put("academicStructure", summarizeAcademic(academic));
        snapshot.put("studentsSummary", summarizeStudents(students));
        snapshot.put("facultySummary", summarizeFaculty(faculty));
        snapshot.put("feeLedgerSummary", summarizeFees(fees, today));
        snapshot.put("userAccountsSummary", summarizeUsers(users));

        try {
            return new ContextPayload(objectMapper.writeValueAsString(snapshot), DATA_SOURCES);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize institutional context", ex);
        }
    }

    private Map<String, Object> summarizeAcademic(AcademicDtos.AcademicOverview overview) {
        if (overview == null) {
            return Map.of();
        }
        List<AcademicDtos.DepartmentResponse> departments = safeList(overview.departments());
        List<AcademicDtos.TermResponse> terms = safeList(overview.terms());
        List<AcademicDtos.ClassResponse> classes = safeList(overview.classes());
        List<AcademicDtos.SubjectResponse> subjects = safeList(overview.subjects());
        List<AcademicDtos.EnrolmentResponse> enrolments = safeList(overview.enrolments());
        List<AcademicDtos.OfferingResponse> offerings = safeList(overview.offerings());

        Map<String, Integer> activeEnrolmentsByClass = new LinkedHashMap<>();
        for (AcademicDtos.EnrolmentResponse enrolment : enrolments) {
            if (enrolment.active()) {
                activeEnrolmentsByClass.merge(enrolment.academicClassName(), 1, Integer::sum);
            }
        }

        List<Map<String, Object>> classesMissingCr = classes.stream()
                .filter(c -> c.active() && c.crStudentId() == null)
                .map(c -> Map.<String, Object>of(
                        "code", c.code(),
                        "name", c.name(),
                        "department", c.departmentName(),
                        "term", c.termName()
                ))
                .toList();

        List<Map<String, Object>> unallocatedOfferings = offerings.stream()
                .filter(o -> o.active() && o.facultyId() == null)
                .map(o -> Map.<String, Object>of(
                        "subject", o.subjectName(),
                        "className", o.academicClassName()
                ))
                .toList();

        List<Map<String, Object>> termSummaries = terms.stream()
                .map(t -> Map.<String, Object>of(
                        "name", t.name(),
                        "startDate", t.startDate().toString(),
                        "endDate", t.endDate().toString(),
                        "active", t.active()
                ))
                .toList();

        List<Map<String, Object>> deptSummaries = departments.stream()
                .map(d -> Map.<String, Object>of(
                        "code", d.code(),
                        "name", d.name(),
                        "active", d.active()
                ))
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("departmentsCount", departments.size());
        result.put("departments", deptSummaries);
        result.put("termsCount", terms.size());
        result.put("terms", termSummaries);
        result.put("totalClasses", classes.size());
        result.put("activeClasses", classes.stream().filter(AcademicDtos.ClassResponse::active).count());
        result.put("classesMissingClassRep", classesMissingCr);
        result.put("subjectsCount", subjects.size());
        result.put("totalEnrolments", enrolments.size());
        result.put("activeEnrolments", enrolments.stream().filter(AcademicDtos.EnrolmentResponse::active).count());
        result.put("activeEnrolmentsByClass", activeEnrolmentsByClass);
        result.put("totalOfferings", offerings.size());
        result.put("activeOfferings", offerings.stream().filter(AcademicDtos.OfferingResponse::active).count());
        result.put("unallocatedOfferingsCount", unallocatedOfferings.size());
        result.put("unallocatedOfferings", unallocatedOfferings);
        return result;
    }

    private Map<String, Object> summarizeStudents(List<StudentResponse> students) {
        long active = 0;
        long archived = 0;
        long activeWithoutLogin = 0;
        Map<String, Map<String, Long>> byDepartment = new LinkedHashMap<>();
        Map<String, Long> activeByYear = new LinkedHashMap<>();

        for (StudentResponse student : students) {
            String dept = safeLabel(student.department());
            Map<String, Long> deptCounts = byDepartment.computeIfAbsent(dept, k -> new LinkedHashMap<>(
                    Map.of("active", 0L, "archived", 0L)
            ));
            if (student.active()) {
                active++;
                deptCounts.put("active", deptCounts.get("active") + 1);
                if (student.accountUsername() == null) {
                    activeWithoutLogin++;
                }
                activeByYear.merge(safeLabel(student.year()), 1L, Long::sum);
            } else {
                archived++;
                deptCounts.put("archived", deptCounts.get("archived") + 1);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", students.size());
        result.put("active", active);
        result.put("archived", archived);
        result.put("activeWithoutPortalLogin", activeWithoutLogin);
        result.put("byDepartment", byDepartment);
        result.put("activeByYear", activeByYear);
        return result;
    }

    private Map<String, Object> summarizeFaculty(List<FacultyDtos.Response> facultyList) {
        long active = 0;
        long archived = 0;
        long activeWithLabAccess = 0;
        long activeWithoutLogin = 0;
        Map<String, Map<String, Long>> byDepartment = new LinkedHashMap<>();
        Map<String, Long> activeByDesignation = new LinkedHashMap<>();

        for (FacultyDtos.Response member : facultyList) {
            String dept = safeLabel(member.department());
            Map<String, Long> deptCounts = byDepartment.computeIfAbsent(dept, k -> new LinkedHashMap<>(
                    Map.of("active", 0L, "archived", 0L, "labAccess", 0L)
            ));
            if (member.active()) {
                active++;
                deptCounts.put("active", deptCounts.get("active") + 1);
                if (member.labAccess()) {
                    activeWithLabAccess++;
                    deptCounts.put("labAccess", deptCounts.get("labAccess") + 1);
                }
                if (member.accountUsername() == null) {
                    activeWithoutLogin++;
                }
                activeByDesignation.merge(safeLabel(member.designation()), 1L, Long::sum);
            } else {
                archived++;
                deptCounts.put("archived", deptCounts.get("archived") + 1);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", facultyList.size());
        result.put("active", active);
        result.put("archived", archived);
        result.put("activeWithLabAccess", activeWithLabAccess);
        result.put("activeWithoutPortalLogin", activeWithoutLogin);
        result.put("byDepartment", byDepartment);
        result.put("activeByDesignation", activeByDesignation);
        return result;
    }

    private Map<String, Object> summarizeFees(List<FeeDtos.Response> fees, LocalDate today) {
        BigDecimal totalBilled = BigDecimal.ZERO;
        BigDecimal totalCollected = BigDecimal.ZERO;
        BigDecimal overdueOutstanding = BigDecimal.ZERO;
        long paidCount = 0;
        long partialCount = 0;
        long pendingCount = 0;
        long overdueCount = 0;

        Map<String, Map<String, Object>> byFeeType = new LinkedHashMap<>();

        for (FeeDtos.Response fee : fees) {
            BigDecimal amount = fee.amount() != null ? fee.amount() : BigDecimal.ZERO;
            BigDecimal paid = fee.paidAmount() != null ? fee.paidAmount() : BigDecimal.ZERO;
            BigDecimal balance = amount.subtract(paid).max(BigDecimal.ZERO);

            totalBilled = totalBilled.add(amount);
            totalCollected = totalCollected.add(paid);

            String status = fee.status() != null ? fee.status().toUpperCase() : "PENDING";
            if ("PAID".equals(status)) paidCount++;
            else if ("PARTIAL".equals(status)) partialCount++;
            else pendingCount++;

            boolean isOverdue = !"PAID".equals(status) && fee.dueDate() != null && fee.dueDate().isBefore(today);
            if (isOverdue) {
                overdueCount++;
                overdueOutstanding = overdueOutstanding.add(balance);
            }

            String type = safeLabel(fee.feeType());
            Map<String, Object> typeMap = byFeeType.computeIfAbsent(type, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("invoices", 0L);
                m.put("billed", BigDecimal.ZERO);
                m.put("collected", BigDecimal.ZERO);
                m.put("outstanding", BigDecimal.ZERO);
                m.put("overdueCount", 0L);
                return m;
            });
            typeMap.put("invoices", (Long) typeMap.get("invoices") + 1);
            typeMap.put("billed", ((BigDecimal) typeMap.get("billed")).add(amount));
            typeMap.put("collected", ((BigDecimal) typeMap.get("collected")).add(paid));
            typeMap.put("outstanding", ((BigDecimal) typeMap.get("outstanding")).add(balance));
            if (isOverdue) {
                typeMap.put("overdueCount", (Long) typeMap.get("overdueCount") + 1);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("currency", "INR");
        result.put("totalInvoices", fees.size());
        result.put("paidInvoices", paidCount);
        result.put("partialInvoices", partialCount);
        result.put("pendingInvoices", pendingCount);
        result.put("overdueUnpaidInvoices", overdueCount);
        result.put("totalBilled", totalBilled);
        result.put("totalCollected", totalCollected);
        result.put("totalOutstanding", totalBilled.subtract(totalCollected).max(BigDecimal.ZERO));
        result.put("overdueOutstanding", overdueOutstanding);
        result.put("byFeeType", byFeeType);
        return result;
    }

    private Map<String, Object> summarizeUsers(List<CreatedUserResponse> users) {
        long enabled = 0;
        long disabled = 0;
        long facultyWithLabAccess = 0;
        Map<String, Map<String, Long>> byRole = new LinkedHashMap<>();

        for (CreatedUserResponse user : users) {
            String role = user.role() != null ? user.role().name() : "UNKNOWN";
            Map<String, Long> roleMap = byRole.computeIfAbsent(role, k -> new LinkedHashMap<>(
                    Map.of("total", 0L, "enabled", 0L, "disabled", 0L)
            ));
            roleMap.put("total", roleMap.get("total") + 1);
            if (user.enabled()) {
                enabled++;
                roleMap.put("enabled", roleMap.get("enabled") + 1);
            } else {
                disabled++;
                roleMap.put("disabled", roleMap.get("disabled") + 1);
            }
            if (user.permissions() != null && user.permissions().stream().anyMatch(p -> "LAB_ACCESS".equals(p.name()))) {
                facultyWithLabAccess++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalAccounts", users.size());
        result.put("enabledAccounts", enabled);
        result.put("disabledAccounts", disabled);
        result.put("accountsWithLabAccess", facultyWithLabAccess);
        result.put("byRole", byRole);
        return result;
    }

    private static <T> List<T> safeList(List<T> items) {
        return items == null ? List.of() : items;
    }

    private static String safeLabel(String value) {
        return (value == null || value.isBlank()) ? "Unspecified" : value.trim();
    }

    public record ContextPayload(String serializedSnapshot, List<String> dataSources) {
    }
}
