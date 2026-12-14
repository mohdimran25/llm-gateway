package com.llmgateway.llm_gateway.provider.ollama;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.llmgateway.llm_gateway.provider.ChatMessage;
import com.llmgateway.llm_gateway.provider.ChatMessage.Role;
import com.llmgateway.llm_gateway.provider.ChatRequest;
import com.llmgateway.llm_gateway.provider.ChatResponse;
import com.llmgateway.llm_gateway.provider.ProviderException;
import com.llmgateway.llm_gateway.provider.ProviderException.Kind;
import com.llmgateway.llm_gateway.provider.TokenUsage;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.web.client.RestClient;

class OllamaProviderTest {

	private static final String OK_BODY = """
			{"model":"qwen2.5:0.5b","created_at":"2026-10-11T10:00:00Z",
			"message":{"role":"assistant","content":"Hello!"},
			"done":true,"done_reason":"stop","total_duration":123,"prompt_eval_count":12,"eval_count":3}""";

	private final MockWebServer server = new MockWebServer();
	private OllamaProvider provider;

	@BeforeEach
	void setUp() throws IOException {
		server.start();
		provider = providerAt(URI.create(server.url("/").toString()), Duration.ofSeconds(5));
	}

	@AfterEach
	void tearDown() {
		server.close();
	}

	@Test
	void translatesRequestToOllamaNativeFormat() throws Exception {
		server.enqueue(json(200, OK_BODY));

		provider.chat(new ChatRequest("qwen2.5:0.5b",
				List.of(new ChatMessage(Role.SYSTEM, "Be brief."), new ChatMessage(Role.USER, "Hi")), 0.2, 50));

		RecordedRequest recorded = server.takeRequest(1, TimeUnit.SECONDS);
		assertThat(recorded.getMethod()).isEqualTo("POST");
		assertThat(recorded.getTarget()).isEqualTo("/api/chat");
		JSONAssert.assertEquals("""
				{"model":"qwen2.5:0.5b","stream":false,
				"messages":[{"role":"system","content":"Be brief."},{"role":"user","content":"Hi"}],
				"options":{"temperature":0.2,"num_predict":50}}""", recorded.getBody().utf8(), JSONCompareMode.STRICT);
	}

	@Test
	void omitsOptionsWhenNoneRequested() throws Exception {
		server.enqueue(json(200, OK_BODY));

		provider.chat(userRequest());

		JSONAssert.assertEquals("""
				{"model":"qwen2.5:0.5b","stream":false,"messages":[{"role":"user","content":"Hi"}]}""",
				server.takeRequest(1, TimeUnit.SECONDS).getBody().utf8(), JSONCompareMode.STRICT);
	}

	@Test
	void mapsResponseIncludingTokenUsage() {
		server.enqueue(json(200, OK_BODY));

		assertThat(provider.chat(userRequest())).isEqualTo(new ChatResponse("ollama", "qwen2.5:0.5b",
				new ChatMessage(Role.ASSISTANT, "Hello!"), "stop", new TokenUsage(12, 3)));
	}

	@Test
	void treatsMissingPromptEvalCountAsZero() {
		server.enqueue(json(200, """
				{"model":"qwen2.5:0.5b","message":{"role":"assistant","content":"Hi"},
				"done":true,"done_reason":"length","eval_count":7}"""));

		ChatResponse response = provider.chat(userRequest());

		assertThat(response.usage()).isEqualTo(new TokenUsage(0, 7));
		assertThat(response.finishReason()).isEqualTo("length");
	}

	@Test
	void unknownModelIsAnInvalidRequest() {
		server.enqueue(json(404, """
				{"error":"model \"nope\" not found, try pulling it first"}"""));

		ProviderException e = failure();

		assertThat(e).hasMessageContaining("not found");
		assertThat(e.kind()).isEqualTo(Kind.INVALID_REQUEST);
		assertThat(e.upstreamStatus()).isEqualTo(404);
	}

	@Test
	void serverErrorIsAnUpstreamErrorWithoutLeakingTheBody() {
		server.enqueue(json(500, """
				{"error":"CUDA out of memory at /internal/path"}"""));

		ProviderException e = failure();

		assertThat(e.kind()).isEqualTo(Kind.UPSTREAM_ERROR);
		assertThat(e.getMessage()).isEqualTo("Provider returned HTTP 500").doesNotContain("CUDA");
	}

	@Test
	void responseWithoutMessageIsAnUpstreamError() {
		server.enqueue(json(200, """
				{"model":"qwen2.5:0.5b","done":true}"""));

		assertThat(failure().kind()).isEqualTo(Kind.UPSTREAM_ERROR);
	}

	@Test
	void slowResponseTimesOut() {
		provider = providerAt(URI.create(server.url("/").toString()), Duration.ofMillis(200));
		server.enqueue(new MockResponse.Builder().code(200).body(OK_BODY).addHeader("Content-Type", "application/json")
				.headersDelay(2, TimeUnit.SECONDS).build());

		assertThat(failure().kind()).isEqualTo(Kind.TIMEOUT);
	}

	@Test
	void connectionRefusedIsUnavailable() throws IOException {
		int closedPort;
		try (var socket = new ServerSocket(0)) {
			closedPort = socket.getLocalPort();
		}
		provider = providerAt(URI.create("http://localhost:" + closedPort), Duration.ofSeconds(5));

		assertThat(failure().kind()).isEqualTo(Kind.UNAVAILABLE);
	}

	private ProviderException failure() {
		return catchThrowableOfType(ProviderException.class, () -> provider.chat(userRequest()));
	}

	private static OllamaProvider providerAt(URI baseUrl, Duration requestTimeout) {
		return new OllamaProvider(RestClient.builder(),
				new OllamaProperties(baseUrl, Duration.ofSeconds(1), requestTimeout));
	}

	private static ChatRequest userRequest() {
		return new ChatRequest("qwen2.5:0.5b", List.of(new ChatMessage(Role.USER, "Hi")), null, null);
	}

	private static MockResponse json(int code, String body) {
		return new MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build();
	}
}