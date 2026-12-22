package io.grimorio.userservice;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.mongodb.client.MongoClient;
import io.grimorio.userservice.domain.Role;
import io.grimorio.userservice.domain.ClientDetails;
import io.grimorio.userservice.domain.TokenClaimsConfiguration;
import io.grimorio.userservice.domain.User;
import io.grimorio.userservice.domain.UserUpdateForm;
import io.grimorio.userservice.exception.DuplicateUserException;
import io.grimorio.userservice.exception.InvalidRequestException;
import io.grimorio.userservice.exception.RoleNotFoundException;
import io.grimorio.userservice.exception.UserNotFoundException;
import io.grimorio.userservice.service.UserServiceImpl;
import io.grimorio.userservice.repo.TokenClaimsConfigurationRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.data.mongodb.uri=mongodb://localhost:27017/userservice",
        "app.security.jwt.secret=test-only-jwt-secret-not-for-production-1234567890"
})
@AutoConfigureMockMvc
class ApiResourcesIntegrationTests {

    private static final Algorithm JWT_ALGORITHM =
            Algorithm.HMAC256("test-only-jwt-secret-not-for-production-1234567890".getBytes());

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserServiceImpl userService;

    @MockitoBean
    private MongoClient mongoClient;

    @MockitoBean
    private TokenClaimsConfigurationRepo tokenClaimsConfigurationRepo;

    @Test
    void loginIssuesAccessAndRefreshTokensForValidFormCredentials() throws Exception {
        UserDetails user = org.springframework.security.core.userdetails.User
                .withUsername("qa-user")
                .password(passwordEncoder.encode("correct-password"))
                .authorities("ROLE_USER")
                .build();
        when(userService.loadUserByUsername("qa-user")).thenReturn(user);
        User tokenUser = new User(
                "user-id", "QA User", "qa-user", "encoded-password", List.of());
        tokenUser.setClientDetails(new ClientDetails(
                "client-a",
                "qa@example.com",
                "tenant-a",
                "engineering",
                List.of("read", "write"),
                List.of("users:read")));
        when(userService.getUser("qa-user")).thenReturn(tokenUser);
        when(tokenClaimsConfigurationRepo.findById("client-a"))
                .thenReturn(java.util.Optional.of(new TokenClaimsConfiguration(
                        "client-a",
                        List.of("user_id", "username", "email", "name", "authorities",
                                "tenant_id", "department", "scope", "permissions", "client_id"))));

        MvcResult result = mockMvc.perform(post("/api/login")
                        .contentType(APPLICATION_FORM_URLENCODED)
                        .param("username", "qa-user")
                        .param("password", "correct-password"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.refresh_token").isNotEmpty())
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals("qa-user", JWT.decode(response.get("access_token").asText()).getSubject());
        assertEquals(
                List.of("ROLE_USER"),
                JWT.decode(response.get("access_token").asText())
                        .getClaim("roles").asList(String.class));
        assertEquals(
                "user-id",
                JWT.decode(response.get("access_token").asText())
                        .getClaim("user_id").asString());
        assertEquals(
                "qa@example.com",
                JWT.decode(response.get("access_token").asText())
                        .getClaim("email").asString());
        assertEquals(
                "read write",
                JWT.decode(response.get("access_token").asText())
                        .getClaim("scope").asString());
        assertEquals("qa-user", JWT.decode(response.get("refresh_token").asText()).getSubject());
    }

    @Test
    void adminCanConfigureClientTokenClaims() throws Exception {
        when(tokenClaimsConfigurationRepo.save(any(TokenClaimsConfiguration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/token/configurations/client-a")
                        .header(AUTHORIZATION, bearerToken("qa-admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"claims":["email","tenant_id","permissions"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientId").value("client-a"))
                .andExpect(jsonPath("$.claims[0]").value("email"));

        verify(tokenClaimsConfigurationRepo).save(any(TokenClaimsConfiguration.class));
    }

    @Test
    void tokenConfigurationRejectsUnsupportedClaims() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/token/configurations/client-a")
                        .header(AUTHORIZATION, bearerToken("qa-admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"claims":["password"]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(tokenClaimsConfigurationRepo);
    }

    @Test
    void tokenConfigurationIsAvailableOnlyToAdminRole() throws Exception {
        mockMvc.perform(get("/api/token/configurations/client-a")
                        .header(AUTHORIZATION, bearerToken("qa-user", "ROLE_USER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/token/configurations/client-a")
                        .header(AUTHORIZATION, bearerToken("qa-root", "ROLE_SUPER_ADMIN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verifyNoInteractions(tokenClaimsConfigurationRepo);
    }

    @Test
    void superAdminCanInspectTokenWithoutReturningRawJwt() throws Exception {
        String inspectedToken = JWT.create()
                .withSubject("qa-user")
                .withClaim("email", "qa@example.com")
                .sign(JWT_ALGORITHM);

        MvcResult result = mockMvc.perform(post("/api/token/debug")
                        .header(AUTHORIZATION, bearerToken("qa-root", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("token", inspectedToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenValid").value(true))
                .andExpect(jsonPath("$.claims.sub").value("qa-user"))
                .andExpect(jsonPath("$.claims.email").value("qa@example.com"))
                .andReturn();

        org.junit.jupiter.api.Assertions.assertFalse(
                result.getResponse().getContentAsString().contains(inspectedToken));
    }

    @Test
    void tokenDebugMarksInvalidSignatureWithoutRejectingTheInspection() throws Exception {
        String invalidSignatureToken = JWT.create()
                .withSubject("untrusted-subject")
                .sign(Algorithm.HMAC256("another-test-secret-that-is-long-enough-123456"));

        mockMvc.perform(post("/api/token/debug")
                        .header(AUTHORIZATION, bearerToken("qa-root", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                java.util.Map.of("token", invalidSignatureToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenValid").value(false))
                .andExpect(jsonPath("$.claims.sub").value("untrusted-subject"));
    }

    @Test
    void nonSuperAdminCannotInspectToken() throws Exception {
        mockMvc.perform(post("/api/token/debug")
                        .header(AUTHORIZATION, bearerToken("qa-admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"not-returned"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void loginRejectsMissingCredentialsWithDocumentedBadRequest() throws Exception {
        mockMvc.perform(post("/api/login")
                        .contentType(APPLICATION_FORM_URLENCODED)
                        .param("username", "qa-user"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_CREDENTIALS"))
                .andExpect(jsonPath("$.path").value("/api/login"));
    }

    @Test
    void loginDoesNotAcceptJsonInsteadOfFormCredentials() throws Exception {
        mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"qa-user","password":"password"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_CREDENTIALS"));
    }

    @Test
    void loginRejectsInvalidPassword() throws Exception {
        UserDetails user = org.springframework.security.core.userdetails.User
                .withUsername("qa-user")
                .password(passwordEncoder.encode("correct-password"))
                .authorities("ROLE_USER")
                .build();
        when(userService.loadUserByUsername("qa-user")).thenReturn(user);

        mockMvc.perform(post("/api/login")
                        .contentType(APPLICATION_FORM_URLENCODED)
                        .param("username", "qa-user")
                        .param("password", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void loginReportsUnavailableAuthenticationService() throws Exception {
        when(userService.loadUserByUsername("qa-user"))
                .thenThrow(new DataAccessResourceFailureException("database unavailable"));

        mockMvc.perform(post("/api/login")
                        .contentType(APPLICATION_FORM_URLENCODED)
                        .param("username", "qa-user")
                        .param("password", "password"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_SERVICE_UNAVAILABLE"));
    }

    @Test
    void refreshReturnsNewAccessTokenAndPreservesRefreshToken() throws Exception {
        String refreshToken = JWT.create().withSubject("qa-user").sign(JWT_ALGORITHM);
        when(userService.getUser("qa-user")).thenReturn(user(
                "qa-user", List.of(new Role("role-user", "ROLE_USER"))));

        MvcResult result = mockMvc.perform(get("/api/token/refresh")
                        .header(AUTHORIZATION, "Bearer " + refreshToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.refresh_token").value(refreshToken))
                .andReturn();

        String accessToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("access_token").asText();
        assertEquals("qa-user", JWT.decode(accessToken).getSubject());
        assertEquals(List.of("ROLE_USER"), JWT.decode(accessToken).getClaim("roles").asList(String.class));
    }

    @Test
    void refreshUsesDocumentedLegacyErrorForInvalidToken() throws Exception {
        mockMvc.perform(get("/api/token/refresh").header(AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isForbidden())
                .andExpect(header().exists("error"))
                .andExpect(jsonPath("$.error_message").isNotEmpty())
                .andExpect(jsonPath("$.code").doesNotExist());
    }

    @Test
    void refreshWithoutHeaderReturnsDocumentedInternalError() throws Exception {
        mockMvc.perform(get("/api/token/refresh"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"));
    }

    @Test
    void sampleRequiresAuthenticationAndReturnsPrincipalDetails() throws Exception {
        mockMvc.perform(get("/api/sample"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(get("/api/sample").header(AUTHORIZATION, bearerToken("qa-user", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Authenticated request"))
                .andExpect(jsonPath("$.username").value("qa-user"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_USER"));
    }

    @Test
    void actuatorHealthRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        MvcResult result = mockMvc.perform(get("/actuator/health")
                        .header(AUTHORIZATION, bearerToken("qa-user", "ROLE_USER")))
                .andReturn();

        assertTrue(result.getResponse().getStatus() == 200 || result.getResponse().getStatus() == 503);
        JsonNode health = objectMapper.readTree(result.getResponse().getContentAsString());
        assertTrue(List.of("UP", "DOWN", "OUT_OF_SERVICE", "UNKNOWN")
                .contains(health.get("status").asText()));
    }

    @Test
    void swaggerUiAndItsOpenApiContractArePublic() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

        mockMvc.perform(get("/openapi.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("openapi: 3.1.0")));

        mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("/openapi.yaml"));
    }

    @Test
    void listUsersRejectsAuthenticatedPrincipalWithoutRequiredRole() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header(AUTHORIZATION, bearerToken("qa-user", "ROLE_MANAGER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verify(userService, never()).getUsers();
    }

    @Test
    void listUsersReturnsUsersWithoutPasswordForSuperAdmin() throws Exception {
        when(userService.getUsers()).thenReturn(List.of(user("qa-user", List.of())));

        mockMvc.perform(get("/api/users")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("qa-user"))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void updateUserReturnsBadRequestForEmptyPatch() throws Exception {
        when(userService.updateUser(eq("qa-user"), any(UserUpdateForm.class)))
                .thenThrow(new InvalidRequestException("At least one user field must be provided"));

        mockMvc.perform(patch("/api/user/qa-user")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void updateUserReturnsNotFoundForUnknownUsername() throws Exception {
        when(userService.updateUser(eq("missing-user"), any(UserUpdateForm.class)))
                .thenThrow(new UserNotFoundException("missing-user"));

        mockMvc.perform(patch("/api/user/missing-user")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Updated name"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void updateUserReturnsNotFoundForUnknownRole() throws Exception {
        when(userService.updateUser(eq("qa-user"), any(UserUpdateForm.class)))
                .thenThrow(new RoleNotFoundException("ROLE_UNKNOWN"));

        mockMvc.perform(patch("/api/user/qa-user")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roles":["ROLE_UNKNOWN"]}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROLE_NOT_FOUND"));
    }

    @Test
    void createUserRejectsMalformedJsonAndBlankRequiredFields() throws Exception {
        String adminToken = bearerToken("pixinguinha", "ROLE_SUPER_ADMIN");

        mockMvc.perform(post("/api/user/save")
                        .header(AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        mockMvc.perform(post("/api/user/save")
                        .header(AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" ","username":"qa-user","password":"password"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        verify(userService, never()).saveUser(any(User.class));
    }

    @Test
    void createUserRejectsUsernameMadeOfRepeatedCharacters() throws Exception {
        mockMvc.perform(post("/api/user/save")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"QA User","username":"aaaaaa","password":"password"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        verify(userService, never()).saveUser(any(User.class));
    }

    @Test
    void createUserReturnsConflictForDuplicateUsername() throws Exception {
        when(userService.saveUser(any(User.class))).thenThrow(new DuplicateUserException());

        mockMvc.perform(post("/api/user/save")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"QA User","username":"qa-user","password":"password"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_ALREADY_EXISTS"));
    }

    @Test
    void adminCanCreateUserWithoutPasswordInResponse() throws Exception {
        when(userService.saveUser(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/user/save")
                        .header(AUTHORIZATION, bearerToken("qa-admin", "ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"QA User","username":"qa-user","password":"plain-password"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/user/save"))
                .andExpect(jsonPath("$.username").value("qa-user"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void createUserIsForbiddenWithoutAdminAuthority() throws Exception {
        mockMvc.perform(post("/api/user/save")
                        .header(AUTHORIZATION, bearerToken("qa-user", "ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"QA User","username":"qa-user","password":"password"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        verify(userService, never()).saveUser(any(User.class));
    }

    @Test
    void createRoleRejectsBlankName() throws Exception {
        when(userService.saveRole(" "))
                .thenThrow(new InvalidRequestException("Role name is required"));

        mockMvc.perform(post("/api/role/save")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void createRoleDoesNotAcceptClientSuppliedId() throws Exception {
        when(userService.saveRole("ROLE_MANAGER"))
                .thenReturn(new Role("generated-id", "ROLE_MANAGER"));

        mockMvc.perform(post("/api/role/save")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":"client-supplied-id","name":"ROLE_MANAGER"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("generated-id"))
                .andExpect(jsonPath("$.name").value("ROLE_MANAGER"));

        verify(userService).saveRole("ROLE_MANAGER");
    }

    @Test
    void roleAssignmentReturnsNotFoundForMissingUserOrRole() throws Exception {
        doThrow(new UserNotFoundException("missing-user"))
                .when(userService).addRoleToUser("missing-user", "ROLE_USER");
        doThrow(new RoleNotFoundException("ROLE_UNKNOWN"))
                .when(userService).addRoleToUser("qa-user", "ROLE_UNKNOWN");
        String adminToken = bearerToken("pixinguinha", "ROLE_SUPER_ADMIN");

        mockMvc.perform(post("/api/form/addtouser")
                        .header(AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"missing-user","roleName":"ROLE_USER"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        mockMvc.perform(post("/api/form/addtouser")
                        .header(AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"qa-user","roleName":"ROLE_UNKNOWN"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROLE_NOT_FOUND"));
    }

    @Test
    void roleAssignmentRejectsMalformedJson() throws Exception {
        mockMvc.perform(post("/api/form/addtouser")
                        .header(AUTHORIZATION, bearerToken("pixinguinha", "ROLE_SUPER_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));

        verify(userService, never()).addRoleToUser(any(), any());
    }

    @Test
    void protectedResourcesReturnStructuredErrors() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/users"));

        mockMvc.perform(get("/api/users")
                        .header(AUTHORIZATION, bearerToken("qa-user", "ROLE_MANAGER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/users"));
    }

    @Test
    void unknownEndpointsReturnNotFoundInsteadOfAuthenticationErrors() throws Exception {
        mockMvc.perform(get("/logins"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENDPOINT_NOT_FOUND"));

        mockMvc.perform(get("/logins").header(AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENDPOINT_NOT_FOUND"));

        mockMvc.perform(post("/logins")
                        .contentType(APPLICATION_FORM_URLENCODED)
                        .param("username", "qa-user")
                        .param("password", "password"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENDPOINT_NOT_FOUND"));
    }

    @Test
    void unmappedMvcEndpointsRequireAuthenticationByDefault() throws Exception {
        mockMvc.perform(get("/test/security-default"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

        mockMvc.perform(get("/test/security-default")
                        .header(AUTHORIZATION, bearerToken("qa-user", "ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(content().string("authenticated"));
    }

    @Test
    void protectedMutationResourcesRejectRequestsWithoutToken() throws Exception {
        mockMvc.perform(patch("/api/user/qa-user")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Updated name"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/user/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"QA User","username":"qa-user","password":"password"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/role/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"ROLE_MANAGER"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/form/addtouser")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"qa-user","roleName":"ROLE_USER"}
                                """))
                .andExpect(status().isUnauthorized());

        verify(userService, never()).updateUser(any(), any());
        verify(userService, never()).saveUser(any());
        verify(userService, never()).saveRole(any(String.class));
        verify(userService, never()).addRoleToUser(any(), any());
    }

    private static String bearerToken(String username, String... roles) {
        return "Bearer " + JWT.create()
                .withSubject(username)
                .withClaim("roles", List.of(roles))
                .sign(JWT_ALGORITHM);
    }

    private static User user(String username, List<Role> roles) {
        return new User("user-id", "QA User", username, "encoded-password", roles);
    }
}
