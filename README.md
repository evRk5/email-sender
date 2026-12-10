# Email Sending Service

A Spring Boot REST service that sends plain-text email through an SMTP relay and stores send history in PostgreSQL. Keycloak issues the bearer tokens used to authorize API calls.

## Run locally with Docker Compose

Use Docker Desktop in Linux container mode or Docker Engine with the Compose plugin. Copy `.env.example` to `.env` and fill in `DEV_DB_PASSWORD` and `DEV_KEYCLOAK_CLIENT_SECRET` with distinct local-only random values. Then start the stack from the repository root.

```sh
docker compose up --build --wait
```

| Service | Default address |
| --- | --- |
| API and Swagger UI | `http://localhost:1003/swagger-ui.html` |
| API readiness | `http://localhost:1003/actuator/health/readiness` |
| Keycloak issuer | `http://localhost:8081/realms/email-realm` |
| Mailpit inbox | `http://localhost:8025` |

The imported Keycloak realm includes the `email-client` service account with both email roles. In PowerShell, use the same client secret you set in `.env` to request a token and send a local test message.

```powershell
$body = @{
    grant_type = 'client_credentials'
    client_id = 'email-client'
    client_secret = Read-Host 'DEV_KEYCLOAK_CLIENT_SECRET'
}
$token = (Invoke-RestMethod -Method Post -Body $body -Uri 'http://localhost:8081/realms/email-realm/protocol/openid-connect/token').access_token
$email = @{ to = 'inbox@example.test'; subject = 'Local test'; body = 'Hello from Docker' } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri 'http://localhost:1003/email-sender/emails' `
    -Headers @{ Authorization = "Bearer $token" } -ContentType 'application/json' -Body $email
```

Open the Mailpit inbox to see the captured message. Update these URLs if you change a port in `.env`. Run `docker compose down` to stop the stack and keep the PostgreSQL volume. The Compose stack uses local development settings. Use the standalone image and the deployment configuration below for production.

## Build and run

Use JDK 21 or later and the Maven wrapper. On Windows, run `.\mvnw.cmd clean verify`. On Unix, run `./mvnw clean verify`. Then start the service with `java -jar target/email-sender-service-0.0.1-SNAPSHOT.jar`.

GitHub Actions builds and tests on Java 21 and validates the Compose configuration on each push and pull request.

Inject these settings into the process with your deployment platform's secret manager and environment configuration. Spring Boot also accepts its standard property overrides.

| Setting | Purpose |
| --- | --- |
| `DB_URL` | PostgreSQL JDBC URL, such as `jdbc:postgresql://db.example.test:5432/email?sslmode=verify-full` |
| `DB_USERNAME`, `DB_PASSWORD` | Database account and secret |
| `JWT_ISSUER_URI` | Exact Keycloak realm issuer from the access token's `iss` claim |
| `JWT_JWK_SET_URI` | Realm signing-key endpoint, typically the issuer URI followed by `/protocol/openid-connect/certs` |
| `JWT_AUDIENCE`, `KEYCLOAK_CLIENT_ID` | Target audience and client whose roles this API trusts. Both default to `email-client`. |
| `SMTP_HOST`, `SMTP_FROM` | SMTP relay hostname and authorized sender address |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | Relay credentials when authentication is enabled |
| `SMTP_PORT`, `SMTP_AUTH`, `SMTP_STARTTLS` | Defaults are `587`, `true`, and `true`. Use `false` for auth or STARTTLS only with a local test relay or an explicitly managed private relay. |
| `SMTP_CONNECTION_TIMEOUT_MS`, `SMTP_READ_TIMEOUT_MS`, `SMTP_WRITE_TIMEOUT_MS` | SMTP timeouts in milliseconds. Defaults are 5000, 10000, and 10000. |
| `SERVER_PORT`, `OPENAPI_ENABLED` | HTTP port defaults to `1003`. Set `OPENAPI_ENABLED=true` to expose `/swagger-ui.html` and `/v3/api-docs` in a controlled environment. |
| `EUREKA_ENABLED`, `EUREKA_REGISTER`, `EUREKA_URL` | Discovery and registration default to off. Set both flags to `true` and set the URL if the deployment uses Eureka registration. |

Revoke the SMTP app password and rotate the database password formerly stored in this project. Remove any copies from deployment settings, old build artifacts, and repository history if those credentials were committed.

### Database

Flyway creates the `emails` table in a clean schema. For an existing database, back up the schema, compare the existing table with [the initial migration](src/main/resources/db/migration/V1__create_emails.sql), and baseline the matching schema at version `1` using Flyway before starting the new version. Hibernate validates the schema on startup. For deployments that use a separate migration account, run the migration during deployment and set `SPRING_FLYWAY_ENABLED=false` on the application process.

## API

Configure Keycloak to include `JWT_AUDIENCE` in access tokens and grant client roles under `KEYCLOAK_CLIENT_ID`. Place the caller's roles in `resource_access.<client-id>.roles`.

| Method and path | Client role | Result |
| --- | --- | --- |
| `POST /email-sender/emails` | `email-send-role` | `201` with the email record after the SMTP relay accepts the message |
| `GET /email-sender/emails` | `email-user-role` | `200` with paginated history. The default page size is 20, capped at 50. Sortable fields are `id`, `date`, `status`, `to`, `from`, and `subject`. |
| `GET /email-sender/emails/{id}` | `email-user-role` | `200` with the email record, or `404` |

Send a JSON object with `to`, `subject`, and `body`. The body limit is 32,768 characters, and the parser bounds the JSON document to 256 KiB. Missing or invalid tokens return `401` and missing roles return `403`. Invalid input returns `400`. If SMTP acceptance cannot be confirmed, the service records `FAILED` and returns `502` when the database can store that outcome.

`SENT` means the SMTP relay accepted the message for delivery. A timeout or a crash can leave delivery uncertain, and an interrupted attempt can remain `PENDING`. Check the relay's records before resending because each POST creates a new send attempt.

### Test locally with Postman

With the Compose stack running, import the [desktop collection](postman/import/Email%20Service.postman_collection.json) and [local environment](postman/import/Email%20Service%20Local.postman_environment.json) into the Postman desktop app. Select **Email Service Local** and set the local value of `keycloakClientSecret` to `DEV_KEYCLOAK_CLIENT_SECRET` from your `.env`. Keep the shared value empty.

Run the collection in order, or send **Get local Keycloak token** first and then **Send an email**, **List email history**, and **Get an email by ID**. The token request fills `accessToken`, and the send request saves the new email ID for the read check. Each run sends one message to the local Mailpit inbox. If the token expires, send the token request again. Use the [Git-native collection](postman/collections/email-service-integration) and [environment template](postman/environments/Email%20Service%20Local.environment.yaml) with Postman CLI. Both sets of files contain empty credential values.

## Deployment checks

- Route traffic through HTTPS. Apply operator-defined request quotas and concurrency limits at the gateway, particularly for callers with the send role. Grant the history role only to trusted operators or services because it can read all stored message bodies.
- Use `GET /actuator/health/liveness` for liveness and `GET /actuator/health/readiness` for readiness. Readiness checks database connectivity. Monitor SMTP failures and review stale `PENDING` records separately. Set a retention policy for email bodies and addresses.
- The integration tests start local JWKS and SMTP stand-ins and default to H2 with Flyway migrations. Set `TEST_DB_URL`, `TEST_DB_USERNAME`, and `TEST_DB_PASSWORD` to run them against a disposable PostgreSQL database. Use the [Postman smoke collection](postman/collections/email-service) after deployment to check liveness and anonymous access.
