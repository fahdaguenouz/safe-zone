package com.buy01.media_service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

// Needs MongoDB and the values from .env (run "source load_env.sh" first)
@EnabledIfEnvironmentVariable(named = "JWT_PUBLIC_KEY", matches = ".+")
@SpringBootTest
class MediaServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
