package io.getarrays.userservice.domain;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RoleToUserForm{
    @NotBlank(message = "must not be blank")
    private String username;
    @NotBlank(message = "must not be blank")
    private String roleName;
}