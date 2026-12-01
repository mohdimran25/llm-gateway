package com.llmgateway.llm_gateway.provider;

public class ProviderException extends RuntimeException{

	private final String provider;
	private final Kind kind;
	private final Integer upstreamStatus;
	
	public ProviderException(String provider, Kind kind, Integer upstreamStatus, String message, Throwable cause) {
		super(message, cause);
		this.provider = provider;
		this.kind = kind;
		this.upstreamStatus = upstreamStatus;
	}
	
	public String provider() {
		return provider;
	}
	
	public Kind kind() {
		return kind;
	}
	
	public Integer upstreamStatus() {
		return upstreamStatus;
	}
	
	public enum Kind {
		INVALID_REQUEST,
		UPSTREAM_ERROR,
		TIMEOUT,
		UNAVAILABLE
	}
}
