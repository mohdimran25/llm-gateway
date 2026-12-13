package com.llmgateway.llm_gateway.provider.ollama;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OllamaChatRequest(String model, List<Message> messages, boolean stream, Options options) {
	
	record Message(String role, String content) {
		
	}
	
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record Options(Double temperature, @JsonProperty("num_predict") Integer numPredict) {
		
	}
}
