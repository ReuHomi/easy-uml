package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RelationNotationTest {

	@Test
	public void designExamples() {
		assertEquals("<<-", RelationNotation.lineType("extension", "none", "solid"));
		assertEquals("<<.", RelationNotation.lineType("extension", "none", "dotted"));
		assertEquals("<<<<<-", RelationNotation.lineType("composition", "none", "solid"));
		assertEquals("->", RelationNotation.lineType("none", "dependency", "solid"));
	}

	@Test
	public void everyEndOnBothSides() {
		assertEquals("-", RelationNotation.lineType("none", "none", "solid"));
		assertEquals("<<<<.>>>>", RelationNotation.lineType("aggregation", "aggregation", "dotted"));
		assertEquals("<->>>>>", RelationNotation.lineType("dependency", "composition", "solid"));
		assertEquals("-()", RelationNotation.lineType("none", "lollipop", "solid"));
		assertEquals("()-", RelationNotation.lineType("lollipop", "none", "solid"));
		assertEquals("->>", RelationNotation.lineType("none", "extension", "solid"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsUnknownEnd() {
		RelationNotation.lineType("arrow", "none", "solid");
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsUnknownLine() {
		RelationNotation.lineType("none", "none", "dashed");
	}
}
