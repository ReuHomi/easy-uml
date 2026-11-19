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
				+ "' 다음에 '--' 또는 '..'이(가) 와야 합니다."));
	}

	@Test
	public void explainsUnsupportedDiagramType() {
		String[] example = examples.get("09-error-unknown");
		ParseError error = ModelJson.parse(example[1]).getErrors().get(0);
		assertEquals("첫 줄은 classDiagram 또는 sequenceDiagram이어야 합니다.", ErrorText.forUser(error, example[0]));
	}

	// 아래 세 값은 진짜 파서(NodeMermaidParser)의 직접 확인 결과에서 옮긴 found·expected·range다.
	// range는 틀린 낱말이 아니라 그 바로 앞 낱말을 가리킨다.
	@Test
	public void explainsExample08WithPrecedingWord() {
		String source = "classDiagram\n  class Animal {\n    +String name\n  }\n  Animal <|- Dog\n";
		SourceRange range = new SourceRange(new SourcePos(5, 9, 60), new SourcePos(5, 11, 62));
		ParseError error = new ParseError("Parse error on line 5:", range, Arrays.asList("LINE", "DOTTED_LINE"), "MINUS");
		assertEquals("5번째 줄 10칸: '<|' 다음에 '--' 또는 '..'이(가) 와야 합니다.", ErrorText.forUser(error, source));
	}

	@Test
	public void explainsUnclosedClassBody() {
		String source = "classDiagram\n  class A {\n";
		SourceRange range = new SourceRange(new SourcePos(2, 10, 23), new SourcePos(2, 11, 24));
		ParseError error = new ParseError("Parse error on line 2:", range, Arrays.asList("STRUCT_STOP", "MEMBER"), "EOF_IN_STRUCT");
		assertEquals("2번째 줄 11칸: 코드가 중간에 끝났습니다. '{' 다음에 '}' 또는 멤버가 와야 합니다.",
				ErrorText.forUser(error, source));
	}

	@Test
	public void explainsMissingMessageTarget() {
		String source = "sequenceDiagram\n  A->>\n";
		SourceRange range = new SourceRange(new SourcePos(2, 3, 19), new SourcePos(2, 6, 22));
		ParseError error = new ParseError("Parse error on line 2:", range, Arrays.asList("+", "-", "()", "ACTOR"), "NEWLINE");
		assertEquals("2번째 줄 4칸: '->>' 다음에 이름이 와야 합니다.", ErrorText.forUser(error, source));
	}

	@Test
	public void explainsEndOfInputWithoutFragment() {
		ParseError error = new ParseError("Parse error on line 1:", null, Collections.singletonList("end"), null);
		assertEquals("코드가 중간에 끝났습니다. 여기에는 end이(가) 와야 합니다.", ErrorText.forUser(error, "loop"));
		ParseError unknown = new ParseError("Parse error on line 1:", null, Collections.singletonList("UNMAPPED"), null);
		assertEquals("코드가 중간에 끝났습니다. 이 부분을 이해하지 못했습니다.", ErrorText.forUser(unknown, "loop"));
	}

	@Test
	public void foundEofIsNotUsedAsFragment() {
		for (String found : Arrays.asList("EOF", "EOF_IN_STRUCT")) {
			ParseError error = new ParseError("Parse error on line 1:", null, Collections.singletonList("end"), found);
			assertEquals("코드가 중간에 끝났습니다. 여기에는 end이(가) 와야 합니다.", ErrorText.forUser(error, "loop"));
		}
	}

	@Test
	public void choosesSubjectParticleByLastWord() {
		assertEquals("이", ErrorText.subjectParticle("이름"));
		assertEquals("가", ErrorText.subjectParticle("멤버"));
		assertEquals("이(가)", ErrorText.subjectParticle("'}'"));
		assertEquals("이(가)", ErrorText.subjectParticle("end"));
	}

	@Test
	public void usesFoundWithoutSourceAndKeepsFirstThreeDistinctHints() {
		SourceRange range = new SourceRange(new SourcePos(1, 0, 0), new SourcePos(1, 1, 1));
		ParseError error = new ParseError("Parse error", range,
				Arrays.asList("UNMAPPED", "ALPHA", "NUM", "NEWLINE", "STRUCT_STOP", "TXT"), "MINUS");
		assertEquals("1번째 줄 1칸: 'MINUS' 다음에 이름 또는 줄바꿈 또는 '}'이(가) 와야 합니다.",
				ErrorText.forUser(error, null));
	}

	@Test
	public void usesFoundForEmptyFragmentAndSkipsUnknownHints() {
		SourcePos start = new SourcePos(1, 0, 0);
		ParseError error = new ParseError("Parse error", new SourceRange(start, start),
				Collections.singletonList("UNMAPPED"), "MINUS");
		assertEquals("1번째 줄 1칸: 'MINUS' 다음을 이해하지 못했습니다.", ErrorText.forUser(error, "-"));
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
