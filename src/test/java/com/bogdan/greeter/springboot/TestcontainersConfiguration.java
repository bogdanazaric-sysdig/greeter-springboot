package com.bogdan.greeter.springboot;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	// compose.yaml is the single source of truth for the image tag, so Dependabot bumps reach the tests too.
	private static final Pattern POSTGRES_IMAGE = Pattern.compile("image:\\s*['\"]?(postgres:[^'\"\\s]+)");

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse(postgresImageFromCompose()));
	}

	static String postgresImageFromCompose() {
		try {
			var matcher = POSTGRES_IMAGE.matcher(Files.readString(Path.of("compose.yaml")));
			if (!matcher.find()) {
				throw new IllegalStateException("No postgres image found in compose.yaml");
			}
			return matcher.group(1);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Cannot read compose.yaml", ex);
		}
	}

}
