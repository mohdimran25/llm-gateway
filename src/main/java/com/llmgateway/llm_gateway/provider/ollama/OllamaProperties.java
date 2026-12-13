package com.llmgateway.llm_gateway.provider.ollama;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import jakarta.validation.constraints.NotNull;

@ConfigurationProperties("gateway.providers.ollama")
public record OllamaProperties(
		@NotNull URI baseUrl,
		@DefaultValue("2s") Duration connectTimeout,
		@DefaultValue("120s") Duration requestTimeout
		) {
		
}
