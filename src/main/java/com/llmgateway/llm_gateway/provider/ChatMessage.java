package com.llmgateway.llm_gateway.provider;

import java.util.Objects;

public record ChatMessage(Role role, String content) {
	
	public ChatMessage {
		Objects.requireNonNull(role, "role");
		Objects.requireNonNull(content, "content");
	}
	
	public enum Role {
		SYSTEM, USER, ASSISTANT
	}
}
