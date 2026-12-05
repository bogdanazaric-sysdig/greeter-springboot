# Greeter (Spring Boot)

REST/JSON greeter backed by PostgreSQL. Greeting templates live in the `greeting` table (Flyway migrations in
`src/main/resources/db/migration`), seeded with `en`, `de`, `fr`, `sr`.

## Run

```bash
./gradlew bootRun          # starts Postgres from compose.yaml via spring-boot-docker-compose
./gradlew bootTestRun      # alternative: Postgres via Testcontainers
```

## API

| Method | Path                    | Description                                   |
|--------|-------------------------|-----------------------------------------------|
| GET    | `/api/greet?name=&lang=`| Render a greeting (defaults: `World`, `en`)   |
| GET    | `/api/greetings`        | List templates                                |
| GET    | `/api/greetings.csv`    | Export templates as CSV                       |
| GET    | `/api/greetings/{id}`   | Get one template                              |
| POST   | `/api/greetings`        | Create `{"language":"it","template":"Ciao, {name}!"}` → 201 + `Location` |
| PUT    | `/api/greetings/{id}`   | Replace a template                            |
| DELETE | `/api/greetings/{id}`   | Delete → 204                                  |

Errors are RFC 9457 `application/problem+json` (400 validation, 404 not found, 409 duplicate language).
Health: `/actuator/health`.

## Test

```bash
./gradlew test             # in-process app on a random port, Postgres in Testcontainers
```

## Dependency updates

Dependabot runs weekly and labels its PRs `easy` (Docker image bump or patch update) or `medium` (minor update).
While an `easy` PR is open, the required check `dependabot/easy-updates` blocks merging other PRs into `main`.

To run Dependabot on demand, go to **Actions → Dependabot on demand → Run workflow**. It needs the repository
secret `DEPENDABOT_CLI_TOKEN`: a fine-grained personal access token for this repository with Contents, Pull
requests and Workflows set to read and write.
