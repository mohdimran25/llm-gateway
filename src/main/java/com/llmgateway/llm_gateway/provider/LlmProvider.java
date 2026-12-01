package com.llmgateway.llm_gateway.provider;

public interface LlmProvider {

	String name();
	
	ChatResponse chat(ChatRequest request);
	
}
