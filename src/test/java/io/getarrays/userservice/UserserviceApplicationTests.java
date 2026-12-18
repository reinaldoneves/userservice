package io.getarrays.userservice;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.Test;
import com.mongodb.client.MongoClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import io.getarrays.userservice.service.UserServiceImpl;

import java.util.Date;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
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
