package com.bogdan.greeter.springboot.greeting;

import com.bogdan.greeter.springboot.greeting.GreetingExceptions.DuplicateLanguageException;
import com.bogdan.greeter.springboot.greeting.GreetingExceptions.GreetingNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class GreetingExceptionHandler {

	@ExceptionHandler(GreetingNotFoundException.class)
	ProblemDetail handleNotFound(GreetingNotFoundException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler(DuplicateLanguageException.class)
	ProblemDetail handleDuplicate(DuplicateLanguageException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
	}

}
