package com.easyuml.parser;

import com.easyuml.parser.model.ParseResult;

/**
 * Mermaid 글을 모델로 해석하는 입구. 다른 영역은 파서를 이 타입으로만 받는다.
 * 지금 구현은 {@link FakeMermaidParser}이다. 진짜 파서(브리지)가 나오면 만드는 곳 한 줄만 바꾼다.
 */
public interface MermaidParser {

	/**
	 * Purpose:  코드창 글 전체를 해석해 모델로 돌려준다.
	 * Requires: text != null. 줄바꿈은 \n만 쓴다(약속 문서 1절)
	 * Ensures:  결과 != null. 결과는 약속 문서 형식을 따른다. 문법 오류는 예외가 아니라 ok == false 결과로 돌려준다
	 * Effects:  구현마다 다르다
	 * Contract: docs/contracts/model-json.md
	 */
	ParseResult parse(String text);
}
