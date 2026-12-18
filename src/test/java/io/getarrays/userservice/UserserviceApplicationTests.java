package io.getarrays.userservice;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.Test;
import com.mongodb.client.MongoClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.getarrays.userservice.domain.User;
import io.getarrays.userservice.service.UserServiceImpl;

import java.util.Date;
import java.util.List;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.data.mongodb.uri=mongodb://localhost:27017/userservice")
@AutoConfigureMockMvc
class UserserviceApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private UserServiceImpl userService;

	@MockitoBean
	private MongoClient mongoClient;

	@Test
	void contextLoads() {
	}

	@Test
	void sampleEndpointRequiresAuthentication() throws Exception {
		mockMvc.perform(get("/api/sample"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void sampleEndpointAcceptsValidAccessTokenAndReturnsItsAuthorities() throws Exception {
		String token = JWT.create()
				.withSubject("pixinguinha")
				.withClaim("roles", java.util.List.of("ROLE_SUPER_ADMIN"))
				.sign(Algorithm.HMAC256("secret".getBytes()));

		mockMvc.perform(get("/api/sample").header(AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("pixinguinha"))
				.andExpect(jsonPath("$.authorities[0]").value("ROLE_SUPER_ADMIN"));
	}

	@Test
	void usersEndpointRequiresAuthentication() throws Exception {
		mockMvc.perform(get("/api/users"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));

		verify(userService, never()).getUsers();
	}

	@Test
	void authenticatedUserWithoutRolesCannotListUsers() throws Exception {
		String token = JWT.create()
				.withSubject("fruciante")
				.withClaim("roles", List.of())
				.sign(Algorithm.HMAC256("secret".getBytes()));

		mockMvc.perform(get("/api/users").header(AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

		verify(userService, never()).getUsers();
	}

	@Test
	void userWithUserRoleCanListUsers() throws Exception {
		String token = JWT.create()
				.withSubject("fruciante")
				.withClaim("roles", List.of("ROLE_USER"))
				.sign(Algorithm.HMAC256("secret".getBytes()));
		when(userService.getUsers()).thenReturn(List.of(
				new User("1", "Fruciante", "fruciante", "encoded-password", List.of())));

		mockMvc.perform(get("/api/users").header(AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].username").value("fruciante"))
				.andExpect(jsonPath("$[0].password").doesNotExist());
	}

	@Test
	void superAdminCanCreateUser() throws Exception {
		String token = JWT.create()
				.withSubject("pixinguinha")
				.withClaim("roles", java.util.List.of("ROLE_SUPER_ADMIN"))
				.sign(Algorithm.HMAC256("secret".getBytes()));
		when(userService.saveUser(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

		mockMvc.perform(post("/api/user/save")
						.header(AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"John Doe","username":"john","password":"change-me"}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.username").value("john"));
	}

	@Test
	void userWithoutAdminAuthorityCannotCreateUser() throws Exception {
		String token = JWT.create()
				.withSubject("moacir_santos")
				.withClaim("roles", java.util.List.of("ROLE_USER"))
				.sign(Algorithm.HMAC256("secret".getBytes()));

		mockMvc.perform(post("/api/user/save")
						.header(AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"John Doe","username":"john","password":"change-me"}
								"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
	}

	@Test
	void expiredAccessTokenReturnsStructuredUnauthorizedResponse() throws Exception {
		String expiredToken = JWT.create()
				.withSubject("pixinguinha")
				.withClaim("roles", java.util.List.of("ROLE_SUPER_ADMIN"))
				.withExpiresAt(new Date(System.currentTimeMillis() - 1_000))
				.sign(Algorithm.HMAC256("secret".getBytes()));

		mockMvc.perform(get("/api/sample").header(AUTHORIZATION, "Bearer " + expiredToken))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"))
				.andExpect(jsonPath("$.timestamp").exists());
	}
}
