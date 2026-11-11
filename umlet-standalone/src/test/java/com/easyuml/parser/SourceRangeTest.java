package com.easyuml.parser;

import static org.junit.Assert.assertEquals;

import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.model.ParseResult;

public class SourceRangeTest {

	private static Map<String, String[]> examples;

	@BeforeClass
	public static void loadExamples() {
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
	}

	@Test
	public void relationRangeGivesStatementText() {
		String[] pair = examples.get("01-class-basic");
		ParseResult result = ModelJson.parse(pair[1]);
		assertEquals("Animal <|-- Dog", result.getClassModel().getRelations().get(0).getRange().textOf(pair[0]));
	}

	@Test
	public void participantRangeCountsKoreanAsUtf16Units() {
		String[] pair = examples.get("06-seq-basic");
		ParseResult result = ModelJson.parse(pair[1]);
		assertEquals("participant A as 앨리스", result.getSequenceModel().getParticipants().get(0).getRange().textOf(pair[0]));
	}
}
