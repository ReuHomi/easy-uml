package com.easyuml.parser;

/**
 * 모델 JSON 글을 모델 객체로 읽지 못했을 때 던진다.
 * 글이 JSON이 아니거나, 약속 문서 형식과 맞지 않거나, schema가 1이 아닐 때다.
 *
 * Contract: docs/contracts/model-json.md
 */
public final class ModelJsonException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ModelJsonException(String message) {
		super(message);
	}

	public ModelJsonException(String message, Throwable cause) {
		super(message, cause);
	}
}
