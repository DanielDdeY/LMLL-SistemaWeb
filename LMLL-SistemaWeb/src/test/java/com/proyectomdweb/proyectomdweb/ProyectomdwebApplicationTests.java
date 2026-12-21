package com.proyectomdweb.proyectomdweb;

import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles("test")
@TestPropertySource("classpath:application-test.properties")
@SpringBootTest
class ProyectomdwebApplicationTests {

	@Test
	void contextLoads(@Autowired DataSource dataSource) throws SQLException {
		try (var conexion = dataSource.getConnection()) {
			assertThat(conexion.getMetaData().getURL()).isEqualTo("jdbc:h2:mem:lmll_test");
		}
	}

}
