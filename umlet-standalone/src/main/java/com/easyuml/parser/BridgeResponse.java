package com.easyuml.parser;

import com.easyuml.parser.model.ParseResult;

/**
 * 브리지 응답 한 줄을 읽은 값. op에 따라 쓰는 칸이 다르다.
 * hello: bridge, mermaid, schema. parse: result. error: message.
 *
 * Contract: docs/parser/bridge-protocol.md
 */
final class BridgeResponse {

	private final Long id;
	private final String op;
	private final String bridge;
	private final String mermaid;
	private final int schema;
	private final String message;
	private final ParseResult result;

	BridgeResponse(Long id, String op, String bridge, String mermaid, int schema, String message, ParseResult result) {
		this.id = id;
		this.op = op;
		this.bridge = bridge;
		this.mermaid = mermaid;
		this.schema = schema;
		this.message = message;
		this.result = result;
	}

	Long getId() {
		return id;
	}

	String getOp() {
		return op;
	}

	String getBridge() {
		return bridge;
	}

	String getMermaid() {
		return mermaid;
	}

	int getSchema() {
		return schema;
	}

	String getMessage() {
		return message;
	}

	ParseResult getResult() {
		return result;
	}
}
