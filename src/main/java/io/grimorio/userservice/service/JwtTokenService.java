package io.grimorio.userservice.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import io.grimorio.userservice.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JwtTokenService {

    private static final long TOKEN_LIFETIME_MILLIS = 10 * 60 * 1000;

    private final Algorithm jwtAlgorithm;
    private final TokenClaimsConfigurationService tokenClaimsConfigurationService;

    public String createAccessToken(User user, Collection<String> authorities, String issuer) {
        List<String> roleNames = authorities.stream().collect(Collectors.toList());
        com.auth0.jwt.JWTCreator.Builder tokenBuilder = JWT.create()
                .withSubject(user.getUsername())
                .withExpiresAt(new Date(System.currentTimeMillis() + TOKEN_LIFETIME_MILLIS))
                .withIssuer(issuer)
                .withClaim("roles", roleNames);
        tokenClaimsConfigurationService.addConfiguredClaims(tokenBuilder, user, roleNames);
        return tokenBuilder.sign(jwtAlgorithm);
    }

    public String createRefreshToken(String username, String issuer) {
        return JWT.create()
                .withSubject(username)
                .withExpiresAt(new Date(System.currentTimeMillis() + TOKEN_LIFETIME_MILLIS))
                .withIssuer(issuer)
                .sign(jwtAlgorithm);
    }
}
