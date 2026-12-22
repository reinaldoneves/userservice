package io.grimorio.userservice.domain;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class TokenDebugRequest {

    @NotBlank
    private String token;
}
