package com.bogdan.greeter.springboot.greeting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GreetingRepository extends JpaRepository<Greeting, Long> {

	Optional<Greeting> findByLanguage(String language);

	boolean existsByLanguage(String language);

	boolean existsByLanguageAndIdNot(String language, Long id);

}
