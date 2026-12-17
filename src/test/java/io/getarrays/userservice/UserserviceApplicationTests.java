package io.getarrays.userservice;

import org.junit.jupiter.api.Test;
import com.mongodb.client.MongoClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import io.getarrays.userservice.service.UserServiceImpl;

@SpringBootTest(properties = "spring.data.mongodb.uri=mongodb://localhost:27017/userservice")
class UserserviceApplicationTests {

	@MockitoBean
	private UserServiceImpl userService;

	@MockitoBean
	private MongoClient mongoClient;

	@Test
	void contextLoads() {
	}

}
