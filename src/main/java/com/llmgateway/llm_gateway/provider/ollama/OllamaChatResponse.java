package com.llmgateway.llm_gateway.provider.ollama;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OllamaChatResponse(
		String model,
		Message message,
		boolean done,
		@JsonProperty("done_reason") String doneReason,
		@JsonProperty("prompt_eval_count") Integer promptEvalCount,
		@JsonProperty("eval_count") Integer evalCount
		) {
	
	@JsonIgnoreProperties(ignoreUnknown = true)
	record Message(String role, String content) {
		
	}
}
