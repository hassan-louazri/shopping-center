package com.storebackend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {"rsa.generate-ephemeral-key=true", "spring.data.mongodb.auto-index-creation=false"})
@ActiveProfiles("dev")
class StoreBackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
