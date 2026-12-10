package org.allright.servergateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"JWT_SECRET=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
		"GATEWAY_CORS_ALLOWED_ORIGINS=http://localhost:5173, https://app.example.com",
		"management.endpoint.health.probes.enabled=true",
		"management.endpoints.web.exposure.include=health,info"
})
class ServerGatewayApplicationTests {

	private static final String FRONTEND_ORIGIN = "https://app.example.com";
	private static final String STOCK_ADJUSTMENTS = "/api/v1/inventory/stock-adjustments";

	@LocalServerPort
	private int port;

	private WebTestClient client;

	@BeforeEach
	void setUp() {
		client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
	}

	@ParameterizedTest
	@ValueSource(strings = {"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"})
	void allowsHealthProbesWithoutAuthentication(String path) {
		client.get().uri(path)
				.exchange()
				.expectStatus().isOk();
	}

	@Test
	void deniesOtherActuatorEndpoints() {
		client.get().uri("/actuator/info")
				.exchange()
				.expectStatus().isUnauthorized();
	}

	@Test
	void allowsPreflightForConfiguredOriginWithoutAuthentication() {
		client.options().uri(STOCK_ADJUSTMENTS)
				.header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization, content-type, idempotency-key")
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN)
				.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
	}

	@Test
	void rejectsPreflightForUnknownOrigin() {
		client.options().uri(STOCK_ADJUSTMENTS)
				.header(HttpHeaders.ORIGIN, "https://unknown.example.com")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.exchange()
				.expectStatus().isForbidden()
				.expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
	}

	@Test
	void stillRequiresJwtForActualRequestFromConfiguredOrigin() {
		client.post().uri(STOCK_ADJUSTMENTS)
				.header(HttpHeaders.ORIGIN, FRONTEND_ORIGIN)
				.exchange()
				.expectStatus().isUnauthorized()
				.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, FRONTEND_ORIGIN);
	}
}
