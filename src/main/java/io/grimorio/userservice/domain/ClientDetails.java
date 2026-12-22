package io.grimorio.userservice.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClientDetails {

    @NotBlank
    private String clientId;
    @Email
    private String email;
    private String tenantId;
    private String department;
    private List<@NotBlank String> scopes;
    private List<@NotBlank String> permissions;
}
