package com.bogdan.greeter.springboot.greeting;

public final class GreetingExceptions {

	private GreetingExceptions() {
	}

	public static class GreetingNotFoundException extends RuntimeException {

		public GreetingNotFoundException(String what) {
			super("Greeting not found: " + what);
		}

	}

	public static class DuplicateLanguageException extends RuntimeException {

		public DuplicateLanguageException(String language) {
			super("Greeting for language '" + language + "' already exists");
		}

	}

}
