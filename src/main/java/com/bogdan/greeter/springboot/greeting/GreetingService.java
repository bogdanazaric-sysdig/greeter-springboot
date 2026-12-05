package com.bogdan.greeter.springboot.greeting;

import com.bogdan.greeter.springboot.greeting.GreetingDtos.GreetingRequest;
import com.bogdan.greeter.springboot.greeting.GreetingExceptions.DuplicateLanguageException;
import com.bogdan.greeter.springboot.greeting.GreetingExceptions.GreetingNotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class GreetingService {

	private final GreetingRepository repository;

	public GreetingService(GreetingRepository repository) {
		this.repository = repository;
	}

	public String greet(String name, String language) {
		Greeting greeting = repository.findByLanguage(language)
			.orElseThrow(() -> new GreetingNotFoundException("language '" + language + "'"));
		return greeting.render(name);
	}

	public List<Greeting> findAll() {
		return repository.findAll(Sort.by("language"));
	}

	public Greeting findById(Long id) {
		return repository.findById(id).orElseThrow(() -> new GreetingNotFoundException("id " + id));
	}

	@Transactional
	public Greeting create(GreetingRequest request) {
		if (repository.existsByLanguage(request.language())) {
			throw new DuplicateLanguageException(request.language());
		}
		return repository.save(new Greeting(request.language(), request.template()));
	}

	@Transactional
	public Greeting update(Long id, GreetingRequest request) {
		Greeting greeting = findById(id);
		if (repository.existsByLanguageAndIdNot(request.language(), id)) {
			throw new DuplicateLanguageException(request.language());
		}
		greeting.setLanguage(request.language());
		greeting.setTemplate(request.template());
		return repository.saveAndFlush(greeting);
	}

	@Transactional
	public void delete(Long id) {
		repository.delete(findById(id));
	}

}
