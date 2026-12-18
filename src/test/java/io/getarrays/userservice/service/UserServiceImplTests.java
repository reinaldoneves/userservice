package io.getarrays.userservice.service;

import io.getarrays.userservice.domain.Role;
import io.getarrays.userservice.domain.User;
import io.getarrays.userservice.exception.DuplicateUserException;
import io.getarrays.userservice.exception.RoleNotFoundException;
import io.getarrays.userservice.exception.UserNotFoundException;
import io.getarrays.userservice.repo.RoleRepo;
import io.getarrays.userservice.repo.UserRepo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTests {

    @Mock
    private UserRepo userRepo;

    @Mock
    private RoleRepo roleRepo;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void addRoleToUserPersistsTheUpdatedUser() {
        User user = new User("user-id", "Alice", "alice", "encoded", new ArrayList<>());
        Role role = new Role("role-id", "ROLE_USER");
        when(userRepo.findByUsername("alice")).thenReturn(user);
        when(roleRepo.findByName("ROLE_USER")).thenReturn(role);

        userService.addRoleToUser("alice", "ROLE_USER");

        assertEquals(1, user.getRoles().size());
        assertEquals(role, user.getRoles().iterator().next());
        verify(userRepo).save(user);
    }

    @Test
    void loadUserByUsernameThrowsSpecificExceptionWhenUserDoesNotExist() {
        when(userRepo.findByUsername("missing")).thenReturn(null);

        assertThrows(UserNotFoundException.class, () -> userService.loadUserByUsername("missing"));
    }

    @Test
    void addRoleToUserThrowsSpecificExceptionWhenRoleDoesNotExist() {
        User user = new User("user-id", "Alice", "alice", "encoded", new ArrayList<>());
        when(userRepo.findByUsername("alice")).thenReturn(user);
        when(roleRepo.findByName("ROLE_UNKNOWN")).thenReturn(null);

        assertThrows(
                RoleNotFoundException.class,
                () -> userService.addRoleToUser("alice", "ROLE_UNKNOWN"));
    }

    @Test
    void saveUserThrowsConflictWhenUsernameAlreadyExists() {
        User user = new User(null, "Alice", "alice", "password", new ArrayList<>());
        when(userRepo.existsByUsername("alice")).thenReturn(true);

        assertThrows(DuplicateUserException.class, () -> userService.saveUser(user));
    }
}
