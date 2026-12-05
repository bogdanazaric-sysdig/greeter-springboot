package com.bogdan.greeter.springboot.greeting;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class GreetingDtos {

	private GreetingDtos() {
	}

	public record GreetingRequest(
			@NotBlank @Pattern(regexp = "[a-z]{2,8}", message = "must be 2-8 lowercase letters") String language,
			@NotBlank @Size(max = 255) @Pattern(regexp = ".*\\{name}.*", message = "must contain {name}") String template) {
	}

	public record GreetingResponse(Long id, String language, String template, Instant createdAt, Instant updatedAt) {

		static GreetingResponse from(Greeting g) {
			return new GreetingResponse(g.getId(), g.getLanguage(), g.getTemplate(), g.getCreatedAt(), g.getUpdatedAt());
		}

	}

	public record GreetResponse(String language, String message) {
	}

}
