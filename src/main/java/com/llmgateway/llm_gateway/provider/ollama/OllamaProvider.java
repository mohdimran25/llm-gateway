package com.llmgateway.llm_gateway.provider.ollama;

import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.llmgateway.llm_gateway.provider.ChatMessage;
import com.llmgateway.llm_gateway.provider.ChatRequest;
import com.llmgateway.llm_gateway.provider.ChatResponse;
import com.llmgateway.llm_gateway.provider.LlmProvider;
import com.llmgateway.llm_gateway.provider.ProviderException;
import com.llmgateway.llm_gateway.provider.ProviderException.Kind;
import com.llmgateway.llm_gateway.provider.TokenUsage;


@Component
public class OllamaProvider implements LlmProvider {

	static final String NAME = "ollama";
	private static final Logger log = LoggerFactory.getLogger(OllamaProvider.class);
	private static final int MAX_LOGGED_BODY_CHARS = 500;
	
	private final RestClient restClient;
	private final OllamaProperties properties;
	
	public OllamaProvider(RestClient.Builder restClientBuilder, OllamaProperties properties) {
		this.properties = properties;
		HttpClient httpClient = HttpClient.newBuilder()
				.connectTimeout(properties.connectTimeout())
				.build();
		
		var requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.requestTimeout());
		this.restClient = restClientBuilder.clone()
				.baseUrl(properties.baseUrl().toString())
				.requestFactory(requestFactory)
				.build();
	}
	
	@Override
	public String name() {
		return NAME;
	}
	
	@Override
	public ChatResponse chat(ChatRequest request) {
		OllamaChatResponse response;
		
		try {
			response = restClient.post()
					.uri("/api/chat")
					.contentType(MediaType.APPLICATION_JSON)
					.body(toOllama(request))
					.retrieve()
					.body(OllamaChatResponse.class);
		} catch(RestClientException e) {
			throw translate(e, request.model());
		}
		return fromOllama(response);
	}
	
	private OllamaChatRequest toOllama(ChatRequest request) {
		var messages = request.messages().stream()
				.map(m -> new OllamaChatRequest.Message(m.role().name().toLowerCase(Locale.ROOT), m.content()))
				.toList();
		
		OllamaChatRequest.Options options = request.temperature() == null && request.maxTokens() == null ? null: new OllamaChatRequest.Options(request.temperature(), request.maxTokens());
		
		return new OllamaChatRequest(request.model(), messages, false, options);
	}
	
	
	private ChatResponse fromOllama(OllamaChatResponse response) {
		if(response == null || response.message() == null || response.message().content() == null) {
			throw new ProviderException(NAME, Kind.UPSTREAM_ERROR, null, "Ollama response had no message", null);
		}
		
		var usage = new TokenUsage(nullToZero(response.promptEvalCount()), nullToZero(response.evalCount()));
		
		String finishReason = "length".equals(response.doneReason()) ? "length" : "stop";
			
		return new ChatResponse(NAME, response.model(), new ChatMessage(ChatMessage.Role.ASSISTANT, response.message().content()), finishReason, usage);
	}
	
	private ProviderException translate(RestClientException error, String model) {
		if(error instanceof RestClientResponseException e) {
			int status = e.getStatusCode().value();
			log.warn("Ollama returned {} for model={}: {}", status, model, truncate(e.getResponseBodyAsString()));
			Kind kind = (status == 400 || status == 404 || status == 422) ? Kind.INVALID_REQUEST : Kind.UPSTREAM_ERROR;
			
			String message = kind == Kind.INVALID_REQUEST ? "Provider rejected the request: " + truncate(e.getResponseBodyAsString())
			: "Provider returned HTTP " + status;
			
			return new ProviderException(NAME, kind, status, message, e);			
		}
		if(error instanceof ResourceAccessException) {
			Throwable cause = error.getCause();
			if(cause instanceof HttpTimeoutException && !(cause instanceof HttpConnectTimeoutException)) {
				log.warn("Ollama timed out after {} for model={}", properties.requestTimeout(), model);
				return new ProviderException(NAME, Kind.TIMEOUT, null, "Provider did not respond within " + properties.requestTimeout(), error);
			}
			log.warn("Could not reach Ollama at {}: {}", properties.baseUrl(), error.getMessage());
			return new ProviderException(NAME, Kind.UNAVAILABLE, null, "Provider is unreachable", error);
		}
		log.warn("Unexpected Error calling Ollama for model={}", model,error);
		return new ProviderException(NAME, Kind.UPSTREAM_ERROR, null, "Provider returned a unstable response", error);
	}
	
	
	private static int nullToZero(Integer value) {
		return value == null ? 0 : value;
	}
	
	private static String truncate(String body) {
		return body.length() <= MAX_LOGGED_BODY_CHARS ? body : body.substring(0,MAX_LOGGED_BODY_CHARS) + "...";
	}
	
}
