package com.bogdan.greeter.springboot.greeting;

import com.bogdan.greeter.springboot.TestcontainersConfiguration;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;


@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GreetingIntegrationTest {

	@LocalServerPort
	int port;

	@Autowired
	GreetingRepository repository;

	RestTestClient client;

	@BeforeEach
	void setUp() {
		client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
	}

	/** Random lowercase code so tests never collide with each other or the seeded languages. */
	private static String uniqueLanguage() {
		var sb = new StringBuilder("x");
		for (int i = 0; i < 7; i++) {
			sb.append((char) ('a' + ThreadLocalRandom.current().nextInt(26)));
		}
		return sb.toString();
	}

	private long createGreeting(String language, String template) {
		var body = client.post()
			.uri("/api/greetings")
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("language", language, "template", template))
			.exchange()
			.expectStatus()
			.isCreated()
			.expectBody(Map.class)
			.returnResult()
			.getResponseBody();
		return ((Number) body.get("id")).longValue();
	}

	@Test
	void greet_usesEnglishAndWorld_byDefault() {
		client.get()
			.uri("/api/greet")
			.exchange()
			.expectStatus()
			.isOk()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
			.expectBody()
			.json("""
					{"language":"en","message":"Hello, World!"}
					""", JsonCompareMode.STRICT);
	}

	@Test
	void greet_rendersTemplateFromDatabase_forRequestedLanguage() {
		client.get()
			.uri("/api/greet?name=Bogdan&lang=sr")
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.language")
			.isEqualTo("sr")
			.jsonPath("$.message")
			.isEqualTo("Zdravo, Bogdan!");
	}

	@Test
	void greet_returns404Problem_whenLanguageUnknown() {
		client.get()
			.uri("/api/greet?name=Bogdan&lang=zz")
			.exchange()
			.expectStatus()
			.isNotFound()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody()
			.jsonPath("$.status")
			.isEqualTo(404)
			.jsonPath("$.detail")
			.isEqualTo("Greeting not found: language 'zz'");
	}

	@Test
	void greet_returns400_whenNameTooLong() {
		client.get()
			.uri("/api/greet?name=" + "a".repeat(101))
			.exchange()
			.expectStatus()
			.isBadRequest()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
	}

	@Test
	void list_returnsSeededGreetings() {
		client.get()
			.uri("/api/greetings")
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$[*].language")
			.value(langs -> assertThat(langs).asInstanceOf(InstanceOfAssertFactories.LIST)
				.contains("de", "en", "fr", "sr"));
	}

	@Test
	void exportCsv_returnsAllGreetings_withQuotedTemplates() {
		String lang = uniqueLanguage();
		long id = createGreeting(lang, "Hi \"there\", {name}!");

		String csv = client.get()
			.uri("/api/greetings.csv")
			.exchange()
			.expectStatus()
			.isOk()
			.expectHeader()
			.contentTypeCompatibleWith("text/csv")
			.expectBody(String.class)
			.returnResult()
			.getResponseBody();

		assertThat(csv).startsWith("id,language,template,createdAt,updatedAt\r\n");
		assertThat(csv).contains(",en,\"Hello, {name}!\",");
		assertThat(csv).containsPattern(id + "," + lang + ",\"Hi \"\"there\"\", \\{name}!\",\\S+,\\S+\r\n");
	}

	@Test
	void create_persistsGreeting_andReturns201WithLocation() {
		String lang = uniqueLanguage();

		client.post()
			.uri("/api/greetings")
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("language", lang, "template", "Ahoy, {name}!"))
			.exchange()
			.expectStatus()
			.isCreated()
			.expectHeader()
			.value("Location", loc -> assertThat(loc).matches("http://localhost:\\d+/api/greetings/\\d+"))
			.expectBody()
			.jsonPath("$.id").isNumber()
			.jsonPath("$.language").isEqualTo(lang)
			.jsonPath("$.template").isEqualTo("Ahoy, {name}!")
			.jsonPath("$.createdAt").isNotEmpty()
			.jsonPath("$.updatedAt").isNotEmpty();

		assertThat(repository.findByLanguage(lang)).get().extracting(Greeting::getTemplate).isEqualTo("Ahoy, {name}!");

		client.get()
			.uri("/api/greet?name=Bogdan&lang=" + lang)
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.message")
			.isEqualTo("Ahoy, Bogdan!");
	}

	@Test
	void create_returns409_whenLanguageAlreadyExists() {
		client.post()
			.uri("/api/greetings")
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("language", "en", "template", "Hi, {name}!"))
			.exchange()
			.expectStatus()
			.isEqualTo(HttpStatus.CONFLICT)
			.expectBody()
			.jsonPath("$.detail")
			.isEqualTo("Greeting for language 'en' already exists");
	}

	@Test
	void create_returns400_whenBodyInvalid() {
		client.post()
			.uri("/api/greetings")
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("language", "EN!", "template", "no placeholder"))
			.exchange()
			.expectStatus()
			.isBadRequest()
			.expectHeader()
			.contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
			.expectBody()
			.jsonPath("$.status")
			.isEqualTo(400);
	}

	@Test
	void get_returnsGreeting_andReturns404WhenMissing() {
		long id = createGreeting(uniqueLanguage(), "Yo, {name}!");

		client.get().uri("/api/greetings/" + id).exchange().expectStatus().isOk()
			.expectBody().jsonPath("$.template").isEqualTo("Yo, {name}!");

		client.get().uri("/api/greetings/999999999").exchange().expectStatus().isNotFound();
	}

	@Test
	void update_changesTemplate_inDatabase() {
		String lang = uniqueLanguage();
		long id = createGreeting(lang, "Yo, {name}!");

		client.put()
			.uri("/api/greetings/" + id)
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("language", lang, "template", "Hey there, {name}!"))
			.exchange()
			.expectStatus()
			.isOk()
			.expectBody()
			.jsonPath("$.template")
			.isEqualTo("Hey there, {name}!");

		assertThat(repository.findById(id)).get().extracting(Greeting::getTemplate).isEqualTo("Hey there, {name}!");
	}

	@Test
	void update_returns409_whenRenamingToExistingLanguage() {
		long id = createGreeting(uniqueLanguage(), "Yo, {name}!");

		client.put()
			.uri("/api/greetings/" + id)
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("language", "de", "template", "Yo, {name}!"))
			.exchange()
			.expectStatus()
			.isEqualTo(HttpStatus.CONFLICT);
	}

	@Test
	void delete_removesGreeting_andSecondDeleteReturns404() {
		long id = createGreeting(uniqueLanguage(), "Bye, {name}!");

		client.delete().uri("/api/greetings/" + id).exchange().expectStatus().isNoContent();
		assertThat(repository.existsById(id)).isFalse();

		client.delete().uri("/api/greetings/" + id).exchange().expectStatus().isNotFound();
	}

}
