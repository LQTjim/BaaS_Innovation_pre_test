package com.baasinnovation.pretest;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.baasinnovation.pretest.support.PostgresIntegrationTest;

import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;

@SpringBootTest
class BaasInnovationPreTestApplicationTests extends PostgresIntegrationTest {

	@Autowired
	private DataSource dataSource;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Test
	void contextLoads() {
	}

	@Test
	void shouldConnectToPostgresAndInitializeJpa() throws Exception {
		// try-with-resources 離開 scope 會自動關閉資源
		try (Connection connection = dataSource.getConnection()) {
			assertThat(connection.isValid(1)).isTrue();
			System.out.println("測試" + connection.getMetaData().getDatabaseProductName());
			assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
		}

		assertThat(entityManagerFactory.isOpen()).isTrue();
	}

}
