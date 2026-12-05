package com.bogdan.greeter.springboot.greeting;

import com.bogdan.greeter.springboot.greeting.GreetingDtos.GreetResponse;
import com.bogdan.greeter.springboot.greeting.GreetingDtos.GreetingRequest;
import com.bogdan.greeter.springboot.greeting.GreetingDtos.GreetingResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.io.StringWriter;
import java.util.List;

@RestController
@RequestMapping("/api")
public class GreetingController {

	private final GreetingService service;

	public GreetingController(GreetingService service) {
		this.service = service;
	}

	@GetMapping("/greet")
	public GreetResponse greet(@RequestParam(defaultValue = "World") @NotBlank @Size(max = 100) String name,
			@RequestParam(defaultValue = "en") String lang) {
		return new GreetResponse(lang, service.greet(name, lang));
	}

	@GetMapping("/greetings")
	public List<GreetingResponse> list() {
		return service.findAll().stream().map(GreetingResponse::from).toList();
	}

	@GetMapping(value = "/greetings.csv", produces = "text/csv")
	public String exportCsv() throws IOException {
		var out = new StringWriter();
		var format = CSVFormat.DEFAULT.builder()
			.setHeader("id", "language", "template", "createdAt", "updatedAt")
			.get();
		try (var printer = new CSVPrinter(out, format)) {
			for (Greeting g : service.findAll()) {
				printer.printRecord(g.getId(), g.getLanguage(), g.getTemplate(), g.getCreatedAt(), g.getUpdatedAt());
			}
		}
		return out.toString();
	}

	@GetMapping("/greetings/{id}")
	public GreetingResponse get(@PathVariable Long id) {
		return GreetingResponse.from(service.findById(id));
	}

	@PostMapping("/greetings")
	public ResponseEntity<GreetingResponse> create(@Valid @RequestBody GreetingRequest request) {
		Greeting created = service.create(request);
		var location = ServletUriComponentsBuilder.fromCurrentRequest()
			.path("/{id}")
			.buildAndExpand(created.getId())
			.toUri();
		return ResponseEntity.created(location).body(GreetingResponse.from(created));
	}

	@PutMapping("/greetings/{id}")
	public GreetingResponse update(@PathVariable Long id, @Valid @RequestBody GreetingRequest request) {
		return GreetingResponse.from(service.update(id, request));
	}

	@DeleteMapping("/greetings/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		service.delete(id);
		return ResponseEntity.noContent().build();
	}

}
