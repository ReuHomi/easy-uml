package com.baselet.control;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Collections;

import org.junit.Test;

import com.baselet.control.enums.FormatLabels;

/**
 * easy-uml #105 B7: 글 보호 표시(TEXT_GUARD)는 서식 해석을 막고, 해석 뒤에는 남지 않는다.
 */
public class StringStyleGuardTest {

	private static final String G = StringStyle.TEXT_GUARD;

	@Test
	public void guardAtStartBlocksFormatAndIsRemoved() {
		StringStyle s = StringStyle.analyzeFormatLabels(G + "*A*");
		assertEquals("*A*", s.getStringWithoutMarkup());
		assertEquals(Collections.emptySet(), s.getFormat());
	}

	@Test
	public void guardInsideWrapStopsAfterOuterFormat() {
		StringStyle s = StringStyle.analyzeFormatLabels("/" + G + "/x//");
		assertEquals("/x/", s.getStringWithoutMarkup());
		assertEquals(Collections.singleton(FormatLabels.ITALIC), s.getFormat());
	}

	@Test
	public void guardsAtBothEndsAreRemovedButInnerOneStays() {
		assertEquals("< a" + G + "b >", StringStyle.analyzeFormatLabels(G + "< a" + G + "b >" + G).getStringWithoutMarkup());
	}

	@Test
	public void textWithoutGuardIsUnchanged() {
		assertEquals("plain", StringStyle.analyzeFormatLabels("plain").getStringWithoutMarkup());
		assertEquals("x", StringStyle.analyzeFormatLabels("_x_").getStringWithoutMarkup());
		assertNull(StringStyle.removeGuard(null));
		assertEquals("", StringStyle.removeGuard(G));
	}
}
