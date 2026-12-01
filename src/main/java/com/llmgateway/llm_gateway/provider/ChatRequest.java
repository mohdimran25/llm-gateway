package com.llmgateway.llm_gateway.provider;

import java.util.List;
import java.util.Objects;

public record ChatRequest(String model, List<ChatMessage> messages, Double temperature, Integer maxTokens) {
	public ChatRequest {
		Objects.requireNonNull(model, "model");
		messages = List.copyOf(messages);
	}
}
