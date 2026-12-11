package com.ims.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AdminAuthorizationTest {

    @Test
    void enforcesAdminRoleOnStudentAndFacultyManagementControllers() {
        PreAuthorize studentAuth = AdminStudentController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(studentAuth);
        assertEquals("hasRole('ADMIN')", studentAuth.value());

        PreAuthorize facultyAuth = AdminFacultyController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(facultyAuth);
        assertEquals("hasRole('ADMIN')", facultyAuth.value());
    }

    @Test
    void exposesDeleteAndDeletionCheckEndpointsUnderAdminSecurityBoundary() throws NoSuchMethodException {
        Method studentDelete = AdminStudentController.class.getMethod("delete", Long.class, org.springframework.security.core.Authentication.class);
        assertNotNull(studentDelete);

        Method facultyDelete = AdminFacultyController.class.getMethod("delete", Long.class, org.springframework.security.core.Authentication.class);
        assertNotNull(facultyDelete);

        Method studentCheck = AdminStudentController.class.getMethod("checkDeletion", Long.class, org.springframework.security.core.Authentication.class);
        assertNotNull(studentCheck);

        Method facultyCheck = AdminFacultyController.class.getMethod("checkDeletion", Long.class, org.springframework.security.core.Authentication.class);
        assertNotNull(facultyCheck);
    }
}
