package com.llmgateway.llm_gateway.provider;

public record ChatResponse(String provide, String model, ChatMessage message, String finishReason, TokenUsage usage) {

}
