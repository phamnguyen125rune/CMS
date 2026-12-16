package IVS.CMS;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class CmsApplicationTests {

	@BeforeAll
	static void loadEnv() {
		CmsApplication.loadDotEnv();
	}

	@Test
	void contextLoads() {
	}

}
