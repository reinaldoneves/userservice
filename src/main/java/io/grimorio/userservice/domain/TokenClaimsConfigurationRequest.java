package io.grimorio.userservice.domain;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class TokenClaimsConfigurationRequest {

    @NotNull
    private List<String> claims;
}
