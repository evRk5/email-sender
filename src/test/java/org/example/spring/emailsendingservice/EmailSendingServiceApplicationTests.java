package org.example.spring.emailsendingservice;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.example.spring.emailsendingservice.common.enums.EmailStatus;
import org.example.spring.emailsendingservice.model.postgresql.EmailRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:emails;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${TEST_DB_USERNAME:sa}",
        "spring.datasource.password=${TEST_DB_PASSWORD:}",
        "spring.mail.host=127.0.0.1",
        "spring.mail.properties[mail.smtp.auth]=false",
        "spring.mail.properties[mail.smtp.starttls.enable]=false",
        "spring.mail.properties[mail.smtp.starttls.required]=false",
        "spring.mail.properties[mail.smtp.timeout]=500",
        "email.sender=sender@example.test",
        "email.keycloak-client-id=integration-client",
        "springdoc.api-docs.enabled=false"
})
class EmailSendingServiceApplicationTests {
    private static final String BASE = "/email-sender/emails";
    private static final String ISSUER = "https://issuer.example.test/realms/email";
    private static final String AUDIENCE = "email-api";
    private static final String READ = "email-user-role";
    private static final String SEND = "email-send-role";
    private static final String MESSAGE = """
            {"to":"inbox@example.test","subject":"Integration test","body":"Test message"}
            """;
    private static final RSAKey KEY = newKey();
    private static final HttpServer JWK_SERVER = startJwkServer();
    private static final GreenMail SMTP = new GreenMail(new ServerSetup(0, "127.0.0.1", ServerSetup.PROTOCOL_SMTP));
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    EmailRepository repository;

    @Autowired
    JavaMailSenderImpl mailSender;

    @DynamicPropertySource
    static void configureDependencies(DynamicPropertyRegistry registry) {
        SMTP.start();
        registry.add("spring.mail.port", () -> SMTP.getSmtp().getPort());
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> ISSUER);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> "http://127.0.0.1:" + JWK_SERVER.getAddress().getPort() + "/jwks");
        registry.add("spring.security.oauth2.resourceserver.jwt.audiences", () -> AUDIENCE);
    }

    @AfterAll
    static void stopDependencies() {
        SMTP.stop();
        JWK_SERVER.stop(0);
    }

    @Test
    void requiresBearerTokensAndTheRoleForEachOperation() throws Exception {
        assertThat(request("POST", BASE, null, MESSAGE).statusCode()).isEqualTo(401);
        assertThat(request("GET", BASE, null, null).statusCode()).isEqualTo(401);
        assertThat(request("POST", BASE, token(READ), MESSAGE).statusCode()).isEqualTo(403);
        assertThat(request("GET", BASE, token(SEND), null).statusCode()).isEqualTo(403);
        assertThat(request("HEAD", BASE, token(SEND), null).statusCode()).isEqualTo(403);
        assertThat(request("GET", BASE, token("email-client", ISSUER, AUDIENCE, KEY, READ), null)
                .statusCode()).isEqualTo(403);
    }

    @Test
    void rejectsTokensWithInvalidIssuerAudienceOrSignature() throws Exception {
        assertThat(request("GET", BASE, token("integration-client", ISSUER, "other-api", KEY, READ), null)
                .statusCode()).isEqualTo(401);
        assertThat(request("GET", BASE,
                token("integration-client", "https://other.example.test", AUDIENCE, KEY, READ), null)
                .statusCode()).isEqualTo(401);
        assertThat(request("GET", BASE, token("integration-client", ISSUER, AUDIENCE, newKey(), READ), null)
                .statusCode()).isEqualTo(401);
    }

    @Test
    void storesAnAcceptedEmailAndReturnsItFromHistory() throws Exception {
        HttpResponse<String> created = request("POST", BASE, token(SEND), MESSAGE);
        assertThat(created.statusCode()).isEqualTo(201);
        var email = json.readTree(created.body());
        assertThat(email.path("status").asString()).isEqualTo("SENT");
        assertThat(email.path("recipient").asString()).isEqualTo("inbox@example.test");
        assertThat(email.path("sender").asString()).isEqualTo("sender@example.test");
        assertThat(SMTP.getReceivedMessages()).anySatisfy(message ->
                assertThat(message.getSubject()).isEqualTo("Integration test"));

        String readToken = token(READ);
        var fetched = request("GET", BASE + "/" + email.path("id").asLong(), readToken, null);
        assertThat(fetched.statusCode()).isEqualTo(200);
        assertThat(json.readTree(fetched.body())).isEqualTo(email);
        var page = request("GET", BASE + "?size=200", readToken, null);
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(json.readTree(page.body()).path("size").asInt()).isEqualTo(50);
    }

    @Test
    void returnsSafeClientErrorsWithoutCreatingAnEmail() throws Exception {
        long count = repository.count();
        String sendToken = token(SEND);
        String readToken = token(READ);
        assertThat(request("POST", BASE, sendToken, "{").statusCode()).isEqualTo(400);
        assertThat(request("POST", BASE, sendToken,
                MESSAGE.replace("Integration test", "One\\r\\nTwo")).statusCode()).isEqualTo(400);
        assertThat(request("POST", BASE, sendToken,
                MESSAGE.replace("Test message", "a".repeat(32769))).statusCode()).isEqualTo(400);
        assertThat(request("POST", BASE, sendToken, " ".repeat(270000) + MESSAGE).statusCode()).isEqualTo(400);
        assertThat(request("GET", BASE + "?sort=invalid", readToken, null).statusCode()).isEqualTo(400);
        assertThat(request("GET", BASE + "/unknown", readToken, null).statusCode()).isEqualTo(400);
        var missing = request("GET", BASE + "/9223372036854775807", readToken, null);
        assertThat(missing.statusCode()).isEqualTo(404);
        var error = json.readTree(missing.body());
        assertThat(error.path("success").asBoolean()).isFalse();
        assertThat(error.path("statusCode").asInt()).isEqualTo(404);
        assertThat(error.path("message").asString()).isEqualTo("Email not found");
        assertThat(error.path("data").isNull()).isTrue();
        assertThat(error.path("timestamp").isString()).isTrue();
        assertThat(repository.count()).isEqualTo(count);
    }

    @Test
    void storesRelayFailureAndReturnsBadGateway() throws Exception {
        long count = repository.count();
        try (ServerSocket stalledRelay = new ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
            mailSender.setPort(stalledRelay.getLocalPort());
            var failure = request("POST", BASE, token(SEND), MESSAGE
                    .replace("Integration test", "Relay failure test"));
            assertThat(failure.statusCode()).isEqualTo(502);
            assertThat(failure.body()).doesNotContain("inbox@example.test", "Relay failure test");
        } finally {
            mailSender.setPort(SMTP.getSmtp().getPort());
        }
        assertThat(repository.count()).isEqualTo(count + 1);
        assertThat(repository.findAll()).anySatisfy(email -> {
            assertThat(email.getSubject()).isEqualTo("Relay failure test");
            assertThat(email.getStatus()).isEqualTo(EmailStatus.FAILED);
        });
    }

    @Test
    void exposesOnlyHealthProbesByDefault() throws Exception {
        assertThat(request("GET", "/actuator/health/liveness", null, null).statusCode()).isEqualTo(200);
        var readiness = request("GET", "/actuator/health/readiness", null, null);
        assertThat(readiness.statusCode()).isEqualTo(200);
        assertThat(readiness.body()).doesNotContain("components", "details");
        assertThat(request("GET", "/actuator/health", null, null).statusCode()).isEqualTo(401);
        assertThat(request("GET", "/v3/api-docs", null, null).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> request(String method, String path, String token, String body)
            throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        return HTTP.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String token(String role) throws JOSEException {
        return token("integration-client", ISSUER, AUDIENCE, KEY, role);
    }

    private static String token(String clientId, String issuer, String audience, RSAKey key, String role)
            throws JOSEException {
        var claims = new JWTClaimsSet.Builder()
                .subject("integration-test")
                .issuer(issuer)
                .audience(audience)
                .expirationTime(Date.from(Instant.now().plusSeconds(60)))
                .claim("resource_access", Map.of(clientId, Map.of("roles", List.of(role))))
                .build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("integration-key").generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Could not create integration test signing key", ex);
        }
    }

    private static HttpServer startJwkServer() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            byte[] jwks = new JWKSet(KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/jwks", exchange -> {
                try (exchange) {
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(200, jwks.length);
                    exchange.getResponseBody().write(jwks);
                }
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException("Could not start integration test JWK server", ex);
        }
    }
}
