package io.grimorio.userservice.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTDecodeException;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import io.grimorio.userservice.domain.ClientDetails;
import io.grimorio.userservice.domain.TokenClaimsConfiguration;
import io.grimorio.userservice.domain.TokenClaimsConfigurationRequest;
import io.grimorio.userservice.domain.TokenDebugResponse;
import io.grimorio.userservice.domain.User;
import io.grimorio.userservice.exception.InvalidRequestException;
import io.grimorio.userservice.repo.TokenClaimsConfigurationRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TokenClaimsConfigurationService {

    private static final Set<String> SUPPORTED_CLAIMS = Set.of(
            "user_id",
            "username",
            "email",
            "name",
            "authorities",
            "tenant_id",
            "department",
            "scope",
            "permissions",
            "client_id");

    private final TokenClaimsConfigurationRepo configurationRepo;
    private final Algorithm jwtAlgorithm;

    public TokenClaimsConfiguration getConfiguration(String clientId) {
        validateClientId(clientId);
        return configurationRepo.findById(clientId)
                .orElseGet(() -> new TokenClaimsConfiguration(clientId, new ArrayList<>()));
    }

    public TokenClaimsConfiguration updateConfiguration(
            String clientId, TokenClaimsConfigurationRequest request) {
        validateClientId(clientId);
        if (request == null || request.getClaims() == null) {
            throw new InvalidRequestException("Claims are required");
        }
        List<String> claims = new ArrayList<>(request.getClaims());
        if (claims.stream().anyMatch(
                claim -> claim == null || !SUPPORTED_CLAIMS.contains(claim))) {
            throw new InvalidRequestException("One or more token claims are not supported");
        }
        if (claims.stream().distinct().count() != claims.size()) {
            throw new InvalidRequestException("Token claims must not contain duplicates");
        }
        return configurationRepo.save(new TokenClaimsConfiguration(clientId, claims));
    }

    public void addConfiguredClaims(
            com.auth0.jwt.JWTCreator.Builder tokenBuilder,
            User user,
            List<String> authorities) {
        ClientDetails details = user.getClientDetails();
        if (details == null || !StringUtils.hasText(details.getClientId())) {
            return;
        }

        TokenClaimsConfiguration configuration = configurationRepo.findById(details.getClientId())
                .orElse(null);
        if (configuration == null || configuration.getClaims() == null) {
            return;
        }

        Map<String, Object> availableClaims = new HashMap<>();
        availableClaims.put("user_id", user.getId());
        availableClaims.put("username", user.getUsername());
        availableClaims.put("email", details.getEmail());
        availableClaims.put("name", user.getName());
        availableClaims.put("authorities", authorities);
        availableClaims.put("tenant_id", details.getTenantId());
        availableClaims.put("department", details.getDepartment());
        availableClaims.put("scope", details.getScopes() == null
                ? null
                : String.join(" ", details.getScopes()));
        availableClaims.put("permissions", details.getPermissions());
        availableClaims.put("client_id", details.getClientId());

        for (String claimName : configuration.getClaims()) {
            Object value = availableClaims.get(claimName);
            if (value instanceof String stringValue) {
                tokenBuilder.withClaim(claimName, stringValue);
            } else if (value instanceof List<?> values
                    && values.stream().allMatch(String.class::isInstance)) {
                tokenBuilder.withArrayClaim(claimName, values.toArray(String[]::new));
            }
        }
    }

    public TokenDebugResponse inspectToken(String token) {
        if (!StringUtils.hasText(token)) {
            throw new InvalidRequestException("Token is required");
        }

        DecodedJWT decoded;
        try {
            decoded = JWT.decode(token);
        } catch (JWTDecodeException exception) {
            throw new InvalidRequestException("Token is not a valid JWT");
        }

        boolean signatureValid;
        try {
            JWTVerifier verifier = JWT.require(jwtAlgorithm).build();
            verifier.verify(token);
            signatureValid = true;
        } catch (JWTVerificationException exception) {
            signatureValid = false;
        }

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("algorithm", decoded.getAlgorithm());
        header.put("type", decoded.getType());
        if (decoded.getKeyId() != null) {
            header.put("keyId", decoded.getKeyId());
        }

        Map<String, Object> claims = new LinkedHashMap<>();
        decoded.getClaims().forEach((name, claim) -> claims.put(name, claim.as(Object.class)));
        return new TokenDebugResponse(header, claims, signatureValid);
    }

    private void validateClientId(String clientId) {
        if (!StringUtils.hasText(clientId)) {
            throw new InvalidRequestException("Client ID is required");
        }
    }
}
