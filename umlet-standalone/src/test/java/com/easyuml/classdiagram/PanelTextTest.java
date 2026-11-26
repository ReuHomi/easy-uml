package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.baselet.control.StringStyle;

public class PanelTextTest {

	private static final String[] SAMPLES = {
			"", "a", "<<", ">>", "<<<", ">>>>", "<<interface>>", "Map<K,List<int>>",
			"a << b >> c", "\\<<", "x<y>z", "<<<<<",
	};

	@Test
	public void escapeQuotesSurvivesUmletReplacement() {
		for (String s : SAMPLES) {
			String escaped = PanelText.escapeQuotes(s);
			assertEquals(s, StringStyle.replaceNotEscaped(escaped));
		}
	}

	@Test
	public void escapeQuotesOnlyAddsBackslashes() {
		assertEquals("\\<<interface\\>>", PanelText.escapeQuotes("<<interface>>"));
		assertEquals("x<y>z", PanelText.escapeQuotes("x<y>z"));
		assertEquals("\\<<\\<<", PanelText.escapeQuotes("<<<<"));
	}

	@Test
	public void convertGenericsHandlesNesting() {
		assertEquals("List<int> items", PanelText.convertGenerics("List~int~ items"));
		assertEquals("List<List<int>>", PanelText.convertGenerics("List~List~int~~"));
		assertEquals("Map<K, V> m", PanelText.convertGenerics("Map~K, V~ m"));
		assertEquals("+get(List<T> xs) T", PanelText.convertGenerics("+get(List~T~ xs) T"));
		assertEquals("plain", PanelText.convertGenerics("plain"));
	}

	@Test
	public void memberLineAppliesClassifiers() {
		assertEquals("+String name", PanelText.memberLine("+String name"));
		assertEquals("_+int count_", PanelText.memberLine("+int count$"));
		assertEquals("/+draw() void/", PanelText.memberLine("+draw() void*"));
		assertEquals("_+of() Box<T>_", PanelText.memberLine("+of() Box~T~$"));
		assertEquals("-Map<K,List<int\\>> m", PanelText.memberLine("-Map~K,List~int~~ m"));
	}

	/** #105 A1: 맨 앞 `~`는 package 가시성이다. 제네릭 시작으로 보지 않는다. */
	@Test
	public void memberLineKeepsPackageVisibility() {
		assertEquals("~int count", PanelText.memberLine("~int count"));
		assertEquals("~getCount() int", PanelText.memberLine("~getCount() int"));
		assertEquals("List<int> items", PanelText.memberLine("List~int~ items"));
		assertEquals("~List<int> items", PanelText.memberLine("~List~int~ items"));
		assertEquals("_~int count_", PanelText.memberLine("~int count$"));
		assertEquals("/~List<int> run()/", PanelText.memberLine("~List~int~ run()*"));
	}

	@Test
	public void memberLineRendersAsOriginalAfterUmletReplacement() {
		String line = PanelText.memberLine("-Map~K,List~int~~ m");
		assertEquals("-Map<K,List<int>> m", StringStyle.replaceNotEscaped(line));
	}

	@Test
	public void nameLineIsBoldAndUsesLabel() {
		assertEquals("*Animal*", PanelText.nameLine("Animal", null));
		assertEquals("*오리*", PanelText.nameLine("오리", null));
		assertEquals("*Box<T>*", PanelText.nameLine("Box", "T"));
		assertEquals("*Box<List<int\\>>*", PanelText.nameLine("Box", "List~int~"));
		assertEquals("*A*B*", PanelText.nameLine("A*B", null));
	}

	@Test
	public void nameLineFormatsAsBoldInUmlet() {
		StringStyle style = StringStyle.analyzeFormatLabels(StringStyle.replaceNotEscaped(PanelText.nameLine("A*B", null)));
		assertEquals("A*B", style.getStringWithoutMarkup());
		assertEquals(java.util.EnumSet.of(com.baselet.control.enums.FormatLabels.BOLD), style.getFormat());
	}

	@Test
	public void annotationLineKeepsGuillemets() {
		assertEquals("<<interface>>", PanelText.annotationLine("interface"));
		assertEquals("«interface»", StringStyle.replaceNotEscaped(PanelText.annotationLine("interface")));
	}
}
