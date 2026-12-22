package io.grimorio.userservice.service;

import io.grimorio.userservice.domain.Role;
import io.grimorio.userservice.domain.User;
import io.grimorio.userservice.domain.UserUpdateForm;

import java.util.List;

public interface UserService {

    User saveUser(User user);
    User updateUser(String username, UserUpdateForm userUpdateForm);
    Role saveRole(String roleName);

    void addRoleToUser(String username, String role);
    User getUser(String username);
    boolean userExists(String username);
    List<User> getUsers();

}
