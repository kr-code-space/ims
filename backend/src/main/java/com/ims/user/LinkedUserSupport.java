package com.ims.user;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

/**
 * Shared lifecycle helpers for optional portal login accounts linked to Faculty and Student profiles.
 */
public final class LinkedUserSupport {

    private LinkedUserSupport() {
    }

    public static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    public static boolean isUsernameInUse(UserRepository userRepository, String username, Long excludeUserId) {
        if (excludeUserId == null) {
            return userRepository.existsByUsername(username);
        }
        return userRepository.existsByUsernameAndIdNot(username, excludeUserId);
    }

    public static UserEntity createLinkedUser(UserRepository userRepository,
                                              PasswordEncoder passwordEncoder,
                                              UserRole role,
                                              Set<UserPermission> permissions,
                                              String username,
                                              String password,
                                              String email,
                                              String firstName,
                                              String lastName,
                                              boolean enabled) {
        if (username == null || password == null || email == null) {
            String label = role == UserRole.FACULTY ? "faculty" : "student";
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Username, password, and email are all required to create a " + label + " login"
            );
        }
        validatePasswordLength(password, role);
        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already in use");
        }

        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(role);
        user.setPermissions(permissions == null ? Set.of() : permissions);
        user.setEnabled(enabled);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);
        return userRepository.save(user);
    }

    public static void updateLinkedUser(UserRepository userRepository,
                                        PasswordEncoder passwordEncoder,
                                        UserEntity user,
                                        UserRole expectedRole,
                                        String rawUsername,
                                        String rawPassword,
                                        String rawEmail,
                                        String firstName,
                                        String lastName,
                                        Set<UserPermission> nextPermissionsOrNull) {
        String username = trimToNull(rawUsername);
        String password = trimToNull(rawPassword);
        String email = trimToNull(rawEmail);

        if (rawUsername != null) {
            if (username == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Username is required for an existing linked login"
                );
            }
            if (!username.equals(user.getUsername())) {
                if (isUsernameInUse(userRepository, username, user.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already in use");
                }
                user.setUsername(username);
            }
        }

        if (rawEmail != null) {
            if (email == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Email address is required for an existing linked login"
                );
            }
            user.setEmail(email);
        }

        if (password != null) {
            validatePasswordLength(password, expectedRole);
            user.setPassword(passwordEncoder.encode(password));
        }

        if (nextPermissionsOrNull != null) {
            user.setPermissions(nextPermissionsOrNull);
        }

        user.setFirstName(firstName);
        user.setLastName(lastName);
        userRepository.save(user);
    }

    public static void syncLinkedAccountStatus(UserRepository userRepository,
                                               UserEntity user,
                                               UserRole expectedRole,
                                               boolean active,
                                               Boolean enableLogin,
                                               String actorUsername) {
        if (user == null) {
            return;
        }
        if (!active) {
            if (actorUsername != null && actorUsername.equals(user.getUsername())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "You cannot deactivate your own currently signed-in account"
                );
            }
            user.setEnabled(false);
            userRepository.save(user);
            return;
        }

        if (Boolean.FALSE.equals(enableLogin)) {
            user.setEnabled(false);
            userRepository.save(user);
            return;
        }

        if (!StringUtils.hasText(user.getUsername())
                || !StringUtils.hasText(user.getEmail())
                || !StringUtils.hasText(user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Linked login account is incomplete and cannot be re-enabled"
            );
        }
        if (user.getRole() != expectedRole) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Linked login account role does not match " + expectedRole.name()
            );
        }
        if (user.getId() != null && userRepository.existsByUsernameAndIdNot(user.getUsername(), user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Linked login username '" + user.getUsername() + "' conflicts with another account"
            );
        }

        user.setEnabled(true);
        userRepository.save(user);
    }

    private static void validatePasswordLength(String password, UserRole role) {
        if (password.length() < 12 || password.length() > 72) {
            String label = role == UserRole.FACULTY ? "Faculty" : "Student";
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    label + " login passwords must be between 12 and 72 characters"
            );
        }
    }
}
