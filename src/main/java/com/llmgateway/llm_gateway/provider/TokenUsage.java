package com.llmgateway.llm_gateway.provider;

public record TokenUsage(int promptTokens, int completionTokens) {
	
	public int totalTokens() {
		return promptTokens + completionTokens;
	}
}
