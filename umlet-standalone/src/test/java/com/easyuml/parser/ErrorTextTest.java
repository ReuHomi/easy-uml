package com.easyuml.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.SourcePos;
import com.easyuml.parser.model.SourceRange;

public class ErrorTextTest {

	private static Map<String, String[]> examples;

	@BeforeClass
	public static void loadExamples() {
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
	}

	@Test
	public void showsClassSyntaxErrorInKorean() {
		String[] example = examples.get("08-error-class");
		ParseError error = ModelJson.parse(example[1]).getErrors().get(0);
		SourceRange range = error.getRange();
		SourcePos start = range.getStart();
		String text = ErrorText.forUser(error, example[0]);
		assertTrue(text, text.startsWith(start.getLine() + "번째 줄 " + (start.getCol() + 1) + "칸: "));
		assertFalse(text, text.contains("Parse error"));
		assertTrue(text, text.endsWith("'" + range.textOf(example[0])
				+ "'을(를) 여기에 쓸 수 없습니다. 여기에는 '--' 또는 '..'이(가) 와야 합니다."));
	}

	@Test
	public void explainsUnsupportedDiagramType() {
		String[] example = examples.get("09-error-unknown");
		ParseError error = ModelJson.parse(example[1]).getErrors().get(0);
		assertEquals("첫 줄은 classDiagram 또는 sequenceDiagram이어야 합니다.", ErrorText.forUser(error, example[0]));
	}

	@Test
	public void explainsEndOfInput() {
		for (String found : Arrays.asList("EOF", null)) {
			ParseError error = new ParseError("Parse error on line 1:", null, Collections.singletonList("end"), found);
			assertEquals("코드가 중간에 끝났습니다. 여기에는 end이(가) 와야 합니다.", ErrorText.forUser(error, "loop"));
		}
	}

	@Test
	public void usesFoundWithoutSourceAndKeepsFirstThreeDistinctHints() {
		SourceRange range = new SourceRange(new SourcePos(1, 0, 0), new SourcePos(1, 1, 1));
		ParseError error = new ParseError("Parse error", range,
				Arrays.asList("UNMAPPED", "ALPHA", "NUM", "NEWLINE", "STRUCT_STOP", "TXT"), "MINUS");
		assertEquals("1번째 줄 1칸: 'MINUS'을(를) 여기에 쓸 수 없습니다. 여기에는 이름 또는 줄바꿈 또는 '}'이(가) 와야 합니다.",
				ErrorText.forUser(error, null));
	}

	@Test
	public void usesFoundForEmptyFragmentAndSkipsUnknownHints() {
		SourcePos start = new SourcePos(1, 0, 0);
		ParseError error = new ParseError("Parse error", new SourceRange(start, start),
				Collections.singletonList("UNMAPPED"), "MINUS");
		assertEquals("1번째 줄 1칸: 'MINUS'을(를) 여기에 쓸 수 없습니다.", ErrorText.forUser(error, "-"));
	}

	@Test
	public void explainsStartupFailureAndKeepsDetails() {
		ParseError error = new ParseError("파서를 시작하지 못했다: bridge missing", null, null, null);
		assertEquals("파서를 시작하지 못했습니다. Node(22.22.2 이상)가 설치되어 있는지 확인하세요. (파서를 시작하지 못했다: bridge missing)",
				ErrorText.forUser(error, ""));
	}

	@Test
	public void explainsParserStopAndTimeout() {
		for (String message : Arrays.asList("파서가 멈췄다. 다음 해석 때 다시 시작한다", "파서 응답 시간 초과. 다음 해석 때 다시 시작한다")) {
			assertEquals("파서가 잠시 멈췄습니다. 다음 입력 때 다시 시작합니다.",
					ErrorText.forUser(new ParseError(message, null, null, null), ""));
		}
	}

	@Test
	public void keepsOtherMessagesAndAddsLineWhenAvailable() {
		String message = "파서 내부 오류: boom";
		assertEquals(message, ErrorText.forUser(new ParseError(message, null, null, null), ""));
		SourcePos start = new SourcePos(2, 0, 1);
		ParseError error = new ParseError(message, new SourceRange(start, start), null, null);
		assertEquals("2번째 줄: 파서 내부 오류: boom", ErrorText.forUser(error, "\n"));
	}
}
