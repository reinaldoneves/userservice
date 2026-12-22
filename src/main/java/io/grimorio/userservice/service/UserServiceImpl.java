package io.grimorio.userservice.service;

import io.grimorio.userservice.domain.Role;
import io.grimorio.userservice.domain.User;
import io.grimorio.userservice.domain.UserUpdateForm;
import io.grimorio.userservice.exception.DuplicateUserException;
import io.grimorio.userservice.exception.InvalidRequestException;
import io.grimorio.userservice.exception.InvalidUserStateException;
import io.grimorio.userservice.exception.RoleNotFoundException;
import io.grimorio.userservice.exception.UserNotFoundException;
import io.grimorio.userservice.repo.RoleRepo;
import io.grimorio.userservice.repo.UserRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService, UserDetailsService {

    private final UserRepo userRepo;
    private final RoleRepo roleRepo;
    private final PasswordEncoder passwordEncoder;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        log.info("Starting method loadUserByUsername");
        try {
            log.debug("Calling UserRepo.findByUsername");
            User user = userRepo.findByUsername(username);
            log.debug("UserRepo.findByUsername completed");
            if (user == null) {
                log.error("User not found: {}", username);
                throw new UserNotFoundException(username);
            }
            validateStoredRoles(user);
            log.info("User {} found in database.", username);

            Collection<SimpleGrantedAuthority> authorities = new ArrayList<>();
            user.getRoles()
                    .forEach(role -> authorities.add(new SimpleGrantedAuthority(role.getName())));

            return new org.springframework.security.core.userdetails.User(
                    user.getUsername(), user.getPassword(), authorities);
        } finally {
            log.info("Finished method loadUserByUsername");
        }
    }

    @Override
    public User saveUser(User user) {
        log.info("Starting method saveUser");
        try {
            if (user == null
                    || !StringUtils.hasText(user.getName())
                    || !StringUtils.hasText(user.getUsername())
                    || !StringUtils.hasText(user.getPassword())) {
                throw new InvalidRequestException("Name, username, and password are required");
            }
            if (user.getId() != null) {
                throw new InvalidRequestException("User ID must not be provided when creating a user");
            }
            if (user.getRoles() == null) {
                user.setRoles(new ArrayList<>());
            }
            if (user.getRoles().stream()
                    .anyMatch(role -> role == null || !StringUtils.hasText(role.getName()))) {
                throw new InvalidRequestException("Each role must have a name");
            }
            if (user.getClientDetails() != null) {
                if (!StringUtils.hasText(user.getClientDetails().getClientId())) {
                    throw new InvalidRequestException(
                            "Client ID is required when client details are provided");
                }
                if (containsBlank(user.getClientDetails().getScopes())
                        || containsBlank(user.getClientDetails().getPermissions())) {
                    throw new InvalidRequestException(
                            "Client scopes and permissions must not contain blank values");
                }
            }
            if (userRepo.existsByUsername(user.getUsername())) {
                throw new DuplicateUserException();
            }
            List<Role> resolvedRoles = new ArrayList<>();
            for (Role requestedRole : user.getRoles()) {
                Role persistedRole = roleRepo.findByName(requestedRole.getName());
                if (persistedRole == null) {
                    throw new RoleNotFoundException(requestedRole.getName());
                }
                if (resolvedRoles.stream()
                            .noneMatch(role -> role.getName().equals(persistedRole.getName()))) {
                    resolvedRoles.add(persistedRole);
                }
            }
            user.setRoles(resolvedRoles);
            user.setPassword(passwordEncoder.encode(user.getPassword()));
            log.debug("Calling UserRepo.save");
            User savedUser = userRepo.save(user);
            log.debug("UserRepo.save completed");
            log.info("User saved successfully");
            return savedUser;
        } finally {
            log.info("Finished method saveUser");
        }
    }

    @Override
    public User updateUser(String username, UserUpdateForm userUpdateForm) {
        log.info("Starting method updateUser");
        try {
            if (userUpdateForm == null
                    || (userUpdateForm.getName() == null
                    && userUpdateForm.getPassword() == null
                    && userUpdateForm.getRoles() == null)) {
                throw new InvalidRequestException("At least one user field must be provided");
            }

            User user = getUser(username);
            if (userUpdateForm.getName() != null) {
                if (!StringUtils.hasText(userUpdateForm.getName())) {
                    throw new InvalidRequestException("Name must not be blank");
                }
                user.setName(userUpdateForm.getName());
            }
            if (userUpdateForm.getPassword() != null) {
                if (!StringUtils.hasText(userUpdateForm.getPassword())) {
                    throw new InvalidRequestException("Password must not be blank");
                }
                user.setPassword(passwordEncoder.encode(userUpdateForm.getPassword()));
            }
            if (userUpdateForm.getRoles() != null) {
                List<Role> updatedRoles = new ArrayList<>();
                for (String roleName : userUpdateForm.getRoles()) {
                    if (!StringUtils.hasText(roleName)) {
                        throw new InvalidRequestException("Role names must not be blank");
                    }
                    Role role = roleRepo.findByName(roleName);
                    if (role == null) {
                        throw new RoleNotFoundException(roleName);
                    }
                    if (updatedRoles.stream().noneMatch(existing -> existing.getName().equals(roleName))) {
                        updatedRoles.add(role);
                    }
                }
                user.setRoles(updatedRoles);
            }
            return userRepo.save(user);
        } finally {
            log.info("Finished method updateUser");
        }
    }

    @Override
    public Role saveRole(String roleName) {
        log.info("Starting method saveRole");
        try {
            if (!StringUtils.hasText(roleName)) {
                throw new InvalidRequestException("Role name is required");
            }
            log.debug("Calling RoleRepo.findByName");
            Role existingRole = roleRepo.findByName(roleName);
            log.debug("RoleRepo.findByName completed");
            if (existingRole != null) {
                log.info("Role already exists");
                return existingRole;
            }
            log.debug("Calling RoleRepo.save");
            Role savedRole = roleRepo.save(new Role(null, roleName));
            log.debug("RoleRepo.save completed");
            log.info("Role saved successfully");
            return savedRole;
        } finally {
            log.info("Finished method saveRole");
        }
    }

    @Override
    public void addRoleToUser(String username, String roleName) {
        log.info("Starting method addRoleToUser");
        try {
            if (!StringUtils.hasText(username) || !StringUtils.hasText(roleName)) {
                throw new InvalidRequestException("Username and role name are required");
            }
            log.debug("Calling UserRepo.findByUsername");
            User user = userRepo.findByUsername(username);
            log.debug("UserRepo.findByUsername completed");
            if (user == null) {
                throw new UserNotFoundException(username);
            }
            validateStoredRoles(user);
            log.debug("Calling RoleRepo.findByName");
            Role roleToAdd = roleRepo.findByName(roleName);
            log.debug("RoleRepo.findByName completed");
            if (roleToAdd == null) {
                throw new RoleNotFoundException(roleName);
            }
            boolean alreadyAssigned = user.getRoles().stream()
                    .anyMatch(role -> role.getName().equals(roleName));
            if (!alreadyAssigned) {
                user.getRoles().add(roleToAdd);
                log.debug("Calling UserRepo.save");
                userRepo.save(user);
                log.debug("UserRepo.save completed");
                log.info("Role assigned to user successfully");
            } else {
                log.info("Role is already assigned to user");
            }
        } finally {
            log.info("Finished method addRoleToUser");
        }
    }

    @Override
    public User getUser(String username) {
        log.info("Starting method getUser");
        try {
            if (!StringUtils.hasText(username)) {
                throw new InvalidRequestException("Username is required");
            }
            log.debug("Calling UserRepo.findByUsername");
            User user = userRepo.findByUsername(username);
            log.debug("UserRepo.findByUsername completed");
            if (user == null) {
                throw new UserNotFoundException(username);
            }
            validateStoredRoles(user);
            return user;
        } finally {
            log.info("Finished method getUser");
        }
    }

    @Override
    public boolean userExists(String username) {
        if (!StringUtils.hasText(username)) {
            throw new InvalidRequestException("Username is required");
        }
        log.debug("Checking whether user exists");
        return userRepo.existsByUsername(username);
    }

    private void validateStoredRoles(User user) {
        if (user.getRoles() == null
                || user.getRoles().stream().anyMatch(role -> role == null || !StringUtils.hasText(role.getName()))) {
            throw new InvalidUserStateException();
        }
    }

    private boolean containsBlank(List<String> values) {
        return values != null && values.stream().anyMatch(value -> !StringUtils.hasText(value));
    }

    @Override
    public List<User> getUsers() {
        log.info("Starting method getUsers");
        try {
            log.debug("Calling UserRepo.findAll");
            List<User> users = userRepo.findAll();
            log.debug("UserRepo.findAll completed");
            return users;
        } finally {
            log.info("Finished method getUsers");
        }
    }

}
