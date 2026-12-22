package io.grimorio.userservice.resources;

import io.grimorio.userservice.domain.TokenClaimsConfiguration;
import io.grimorio.userservice.domain.TokenClaimsConfigurationRequest;
import io.grimorio.userservice.domain.TokenDebugRequest;
import io.grimorio.userservice.domain.TokenDebugResponse;
import io.grimorio.userservice.service.TokenClaimsConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/token")
@RequiredArgsConstructor
public class TokenResource {

    private final TokenClaimsConfigurationService tokenClaimsConfigurationService;

    @GetMapping("/configurations/{clientId}")
    public ResponseEntity<TokenClaimsConfiguration> getConfiguration(
            @PathVariable String clientId) {
        return ResponseEntity.ok(tokenClaimsConfigurationService.getConfiguration(clientId));
    }

    @PutMapping("/configurations/{clientId}")
    public ResponseEntity<TokenClaimsConfiguration> updateConfiguration(
            @PathVariable String clientId,
            @Valid @RequestBody TokenClaimsConfigurationRequest request) {
        return ResponseEntity.ok(
                tokenClaimsConfigurationService.updateConfiguration(clientId, request));
    }

    @PostMapping("/debug")
    public ResponseEntity<TokenDebugResponse> inspectToken(
            @Valid @RequestBody TokenDebugRequest request) {
        return ResponseEntity.ok(tokenClaimsConfigurationService.inspectToken(request.getToken()));
    }
}
