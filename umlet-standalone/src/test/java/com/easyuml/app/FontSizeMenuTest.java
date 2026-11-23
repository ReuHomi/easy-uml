package com.easyuml.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FontSizeMenuTest {
	@Test
	public void appendsSizeWithoutMovingOtherLines() {
		assertEquals("제목\nbg=white\nlayer=2\ngroup=3\nfontsize=18",
				FontSizeMenu.withFontSize("제목\nbg=white\nlayer=2\ngroup=3", 18));
		assertEquals("fontsize=10", FontSizeMenu.withFontSize("", 10));
		assertEquals("제목\n\nfontsize=24\n", FontSizeMenu.withFontSize("제목\n\n", 24));
	}

	@Test
	public void replacesSizeInPlace() {
		assertEquals("bg=white\nfontsize=20\nlayer=2\n\ngroup=3\n",
				FontSizeMenu.withFontSize("bg=white\nfontsize=12.5\nlayer=2\n\ngroup=3\n", 20));
	}

	@Test
	public void removesOnlySizeLinesForDefault() {
		assertEquals("bg=white\nlayer=2\ngroup=3\n",
				FontSizeMenu.withFontSize("fontsize=10\nbg=white\nfontsize=12\nlayer=2\ngroup=3\nfontsize=24\n", 14));
		assertEquals("", FontSizeMenu.withFontSize("fontsize=24", 14));
		String unchanged = "// fontsize=18\n fontsize=20\n제목 fontsize=24\n";
		assertEquals(unchanged, FontSizeMenu.withFontSize(unchanged, 14));
	}
}
