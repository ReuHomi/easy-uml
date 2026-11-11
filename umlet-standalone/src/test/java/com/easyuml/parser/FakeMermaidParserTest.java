package com.easyuml.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.ParseResult;

public class FakeMermaidParserTest {

	private static Map<String, String[]> examples;
	private static MermaidParser parser;

	@BeforeClass
	public static void setUp() {
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		parser = FakeMermaidParser.fromRepository();
	}

	@Test
	public void everyExampleTextGivesItsJsonResult() {
		for (Map.Entry<String, String[]> entry : examples.entrySet()) {
			assertEquals(entry.getKey(), ModelJson.parse(entry.getValue()[1]), parser.parse(entry.getValue()[0]));
		}
	}

	@Test
	public void eachCallGivesEqualButNewResult() {
		String text = examples.get("01-class-basic")[0];
		ParseResult first = parser.parse(text);
		ParseResult second = parser.parse(text);
		assertEquals(first, second);
		assertNotSame(first, second);
	}

	@Test
	public void unknownTextGivesFailure() {
		ParseResult result = parser.parse("classDiagram\n  class X\n");
		assertFalse(result.isOk());
		assertEquals(1, result.getSchema());
		assertNull(result.getKind());
		assertNull(result.getClassModel());
		assertNull(result.getSequenceModel());
		assertEquals(1, result.getErrors().size());
		ParseError error = result.getErrors().get(0);
		assertEquals("예시에 없는 코드", error.getMessage());
		assertNull(error.getRange());
		assertTrue(error.getExpected().isEmpty());
		assertNull(error.getFound());
	}

	@Test(expected = UnsupportedOperationException.class)
	public void resultListsCannotBeChanged() {
		ParseResult result = parser.parse(examples.get("01-class-basic")[0]);
		result.getClassModel().getClasses().add(new ClassNode("X", "X", null, null, null, true, null, null));
	}

	@Test(expected = UnsupportedOperationException.class)
	public void errorListCannotBeChanged() {
		parser.parse("not an example").getErrors().clear();
	}
}
