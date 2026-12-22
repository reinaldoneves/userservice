package io.grimorio.userservice.service;

import io.grimorio.userservice.domain.Role;
import io.grimorio.userservice.domain.ClientDetails;
import io.grimorio.userservice.domain.User;
import io.grimorio.userservice.domain.UserUpdateForm;
import io.grimorio.userservice.exception.DuplicateUserException;
import io.grimorio.userservice.exception.InvalidRequestException;
import io.grimorio.userservice.exception.RoleNotFoundException;
import io.grimorio.userservice.exception.UserNotFoundException;
import io.grimorio.userservice.repo.RoleRepo;
import io.grimorio.userservice.repo.UserRepo;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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

    @Test
    void saveUserEncodesPasswordBeforePersisting() {
        User user = new User(null, "Alice", "alice", "plain-password", new ArrayList<>());
        when(userRepo.existsByUsername("alice")).thenReturn(false);
        when(passwordEncoder.encode("plain-password")).thenReturn("encoded-password");
        when(userRepo.save(user)).thenReturn(user);

        User savedUser = userService.saveUser(user);

        assertEquals("encoded-password", savedUser.getPassword());
        verify(userRepo).save(user);
    }

    @Test
    void saveUserResolvesRoleReferencesBeforePersisting() {
        Role persistedRole = new Role("role-id", "ROLE_USER");
        User user = new User(
                null,
                "Alice",
                "alice",
                "plain-password",
                new ArrayList<>(List.of(new Role(null, "ROLE_USER"))));
        when(userRepo.existsByUsername("alice")).thenReturn(false);
        when(roleRepo.findByName("ROLE_USER")).thenReturn(persistedRole);
        when(passwordEncoder.encode("plain-password")).thenReturn("encoded-password");
        when(userRepo.save(user)).thenReturn(user);

        User savedUser = userService.saveUser(user);

        assertEquals(List.of(persistedRole), savedUser.getRoles());
        verify(userRepo).save(user);
    }

    @Test
    void saveUserRejectsUnknownRoleBeforePersisting() {
        User user = new User(
                null,
                "Alice",
                "alice",
                "plain-password",
                new ArrayList<>(List.of(new Role(null, "ROLE_UNKNOWN"))));
        when(userRepo.existsByUsername("alice")).thenReturn(false);
        when(roleRepo.findByName("ROLE_UNKNOWN")).thenReturn(null);

        assertThrows(RoleNotFoundException.class, () -> userService.saveUser(user));

        verify(userRepo, never()).save(user);
    }

    @Test
    void saveUserRejectsClientSuppliedIdToPreventOverwritingExistingUser() {
        User user = new User("51", "Alice", "alice", "password", new ArrayList<>());

        assertThrows(InvalidRequestException.class, () -> userService.saveUser(user));

        verify(userRepo, never()).existsByUsername("alice");
        verify(userRepo, never()).save(user);
    }

    @Test
    void saveUserRejectsBlankRequiredFieldsBeforeRepositoryAccess() {
        User user = new User(null, " ", "alice", "password", new ArrayList<>());

        assertThrows(InvalidRequestException.class, () -> userService.saveUser(user));

        verify(userRepo, never()).save(user);
    }

    @Test
    void saveUserRejectsClientDetailsWithoutClientId() {
        User user = new User(null, "Alice", "alice", "password", new ArrayList<>());
        user.setClientDetails(new ClientDetails(null, "alice@example.com", null, null, null, null));

        assertThrows(InvalidRequestException.class, () -> userService.saveUser(user));

        verify(userRepo, never()).existsByUsername("alice");
    }

    @Test
    void saveUserRejectsBlankClientScope() {
        User user = new User(null, "Alice", "alice", "password", new ArrayList<>());
        user.setClientDetails(new ClientDetails(
                "client-a", null, null, null, List.of(" "), null));

        assertThrows(InvalidRequestException.class, () -> userService.saveUser(user));

        verify(userRepo, never()).existsByUsername("alice");
    }

    @Test
    void saveRoleCreatesNewRole() {
        when(roleRepo.findByName("ROLE_MANAGER")).thenReturn(null);
        when(roleRepo.save(any(Role.class))).thenAnswer(invocation -> {
            Role roleToSave = invocation.getArgument(0);
            return new Role("generated-id", roleToSave.getName());
        });

        Role savedRole = userService.saveRole("ROLE_MANAGER");

        assertEquals("generated-id", savedRole.getId());
        assertEquals("ROLE_MANAGER", savedRole.getName());
        ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);
        verify(roleRepo).save(roleCaptor.capture());
        assertNull(roleCaptor.getValue().getId());
    }

    @Test
    void saveRoleReturnsExistingRoleWithoutCreatingDuplicate() {
        Role existingRole = new Role("role-id", "ROLE_USER");
        when(roleRepo.findByName("ROLE_USER")).thenReturn(existingRole);

        assertEquals(existingRole, userService.saveRole("ROLE_USER"));

        verify(roleRepo, never()).save(any(Role.class));
    }

    @Test
    void saveRoleRejectsBlankName() {
        assertThrows(InvalidRequestException.class, () -> userService.saveRole(" "));
    }

    @Test
    void updateUserUpdatesProvidedFieldsAndEncodesPassword() {
        User user = new User(
                "user-id",
                "Alice",
                "alice",
                "old-encoded-password",
                new ArrayList<>(List.of(new Role("user-role", "ROLE_USER"))));
        Role adminRole = new Role("admin-role", "ROLE_ADMIN");
        UserUpdateForm form = new UserUpdateForm();
        form.setName("Alice Updated");
        form.setPassword("new-password");
        form.setRoles(List.of("ROLE_ADMIN"));

        when(userRepo.findByUsername("alice")).thenReturn(user);
        when(roleRepo.findByName("ROLE_ADMIN")).thenReturn(adminRole);
        when(passwordEncoder.encode("new-password")).thenReturn("new-encoded-password");
        when(userRepo.save(user)).thenReturn(user);

        User updatedUser = userService.updateUser("alice", form);

        assertEquals("Alice Updated", updatedUser.getName());
        assertEquals("alice", updatedUser.getUsername());
        assertEquals("new-encoded-password", updatedUser.getPassword());
        assertEquals(List.of(adminRole), updatedUser.getRoles());
        verify(userRepo).save(user);
    }

    @Test
    void updateUserRejectsAnEmptyPatch() {
        assertThrows(
                InvalidRequestException.class,
                () -> userService.updateUser("alice", new UserUpdateForm()));
    }

    @Test
    void updateUserPreservesFieldsOmittedFromPatch() {
        List<Role> existingRoles = new ArrayList<>(List.of(new Role("user-role", "ROLE_USER")));
        User user = new User("user-id", "Alice", "alice", "encoded-password", existingRoles);
        UserUpdateForm form = new UserUpdateForm();
        form.setName("Alice Updated");
        when(userRepo.findByUsername("alice")).thenReturn(user);
        when(userRepo.save(user)).thenReturn(user);

        User updatedUser = userService.updateUser("alice", form);

        assertEquals("Alice Updated", updatedUser.getName());
        assertEquals("encoded-password", updatedUser.getPassword());
        assertEquals(existingRoles, updatedUser.getRoles());
    }

    @Test
    void updateUserCanRemoveAllRolesWithEmptyRoleList() {
        User user = new User(
                "user-id",
                "Alice",
                "alice",
                "encoded-password",
                new ArrayList<>(List.of(new Role("user-role", "ROLE_USER"))));
        UserUpdateForm form = new UserUpdateForm();
        form.setRoles(List.of());
        when(userRepo.findByUsername("alice")).thenReturn(user);
        when(userRepo.save(user)).thenReturn(user);

        User updatedUser = userService.updateUser("alice", form);

        assertEquals(List.of(), updatedUser.getRoles());
    }
}
