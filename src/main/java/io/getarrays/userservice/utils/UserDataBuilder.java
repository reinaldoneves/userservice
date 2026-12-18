package io.getarrays.userservice.utils;

import io.getarrays.userservice.domain.Role;
import io.getarrays.userservice.domain.User;
import io.getarrays.userservice.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserDataBuilder implements CommandLineRunner {

    private final UserService userService;

    @Override
    public void run(String... args) {
        log.info("Initializing sample users and roles");
        createRoles();
        createUsers();
        assignRoles();
        log.info("Sample users and roles initialized");
    }

    private void createRoles() {
        userService.saveRole(new Role(null, "ROLE_USER"));
        userService.saveRole(new Role(null, "ROLE_MANAGER"));
        userService.saveRole(new Role(null, "ROLE_ADMIN"));
        userService.saveRole(new Role(null, "ROLE_SUPER_ADMIN"));
    }

    private void createUsers() {
        createUserIfAbsent("Pixinguinha", "pixinguinha");
        createUserIfAbsent("Moacir Santos", "moacir_santos");
        createUserIfAbsent("Garoto", "garoto");
        createUserIfAbsent("Baden Powell", "baden_powell");
    }

    private void createUserIfAbsent(String name, String username) {
        if (!userService.userExists(username)) {
            userService.saveUser(new User(null, name, username, "123456", new ArrayList<>()));
        }
    }

    private void assignRoles() {
        userService.addRoleToUser("pixinguinha", "ROLE_SUPER_ADMIN");
        userService.addRoleToUser("moacir_santos", "ROLE_USER");
        userService.addRoleToUser("moacir_santos", "ROLE_MANAGER");
        userService.addRoleToUser("garoto", "ROLE_MANAGER");
        userService.addRoleToUser("baden_powell", "ROLE_USER");
        userService.addRoleToUser("baden_powell", "ROLE_ADMIN");
    }
}
