package com.easyuml.parser;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.easyuml.parser.model.ParseResult;

/**
 * 진짜 파서의 대역이다. 약속 예시에 대해서만 미리 만든 정답을 돌려준다.
 * 다른 영역의 테스트는 이 클래스를 MermaidParser 타입으로만 받는다.
 */
public final class FakeMermaidParser implements MermaidParser {

	static final String UNKNOWN_TEXT = "예시에 없는 코드";

	private final Map<String, String[]> examples;

	public FakeMermaidParser(Path examplesDir) {
		this.examples = new LinkedHashMap<String, String[]>(ExampleFiles.load(examplesDir));
	}

	public static FakeMermaidParser fromRepository() {
		return new FakeMermaidParser(ExampleFiles.locateDirectory());
	}

	/**
	 * Purpose:  약속 예시의 .mmd와 같은 글에 그 예시의 .json 정답을 돌려준다.
	 * Requires: text != null. 줄바꿈은 \n만 쓴다(약속 문서 1절)
	 * Ensures:  (어떤 예시 e에 대해 e.mmd.equals(text)) ==> result.equals(ModelJson.parse(e.json))
	 *           그런 예시가 없으면 result.equals(ParseResult.failure("예시에 없는 코드"))
	 *           부를 때마다 result는 새 객체다.
	 * Effects:  없음 (생성자에서 읽어 둔 예시만 쓴다)
	 * Contract: docs/contracts/model-json.md
	 */
	@Override
	public ParseResult parse(String text) {
		for (String[] pair : examples.values()) {
			if (pair[0].equals(text)) {
				return ModelJson.parse(pair[1]);
			}
		}
		return ParseResult.failure(UNKNOWN_TEXT);
	}
}
