package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.baselet.diagram.draw.helper.ColorOwn;

public class ColorTextTest {

	@Test
	public void expandsThreeDigitHex() {
		assertEquals("#ff99ff", ColorText.toUmletColor("#f9f"));
		assertEquals("#ffdddd", ColorText.toUmletColor("#FDD"));
		assertEquals("#333333", ColorText.toUmletColor("#333"));
	}

	@Test
	public void keepsSixDigitHexAndNames() {
		assertEquals("#a1b2c3", ColorText.toUmletColor("#A1B2C3"));
		assertEquals("red", ColorText.toUmletColor("red"));
		assertEquals("#12", ColorText.toUmletColor("#12"));
		assertEquals("#ggg", ColorText.toUmletColor("#ggg"));
	}

	@Test
	public void umletReadsExpandedColorAsIntended() {
		ColorOwn c = new ColorOwn(ColorText.toUmletColor("#f9f"));
		assertEquals(255, c.getRed());
		assertEquals(153, c.getGreen());
		assertEquals(255, c.getBlue());
	}

	@Test
	public void picksFillAndStrokeInOrder() {
		assertEquals(Arrays.asList("bg=#ff99ff"), ColorText.colorSettings("fill:#f9f"));
		assertEquals(Arrays.asList("bg=#ff99ff", "fg=#333333"),
				ColorText.colorSettings("fill:#f9f,stroke:#333,stroke-width:4px"));
		assertEquals(Arrays.asList("fg=#333333", "bg=#ffdddd"),
				ColorText.colorSettings(" stroke : #333 , fill:#fdd"));
		assertEquals(Collections.emptyList(), ColorText.colorSettings("stroke-width:4px,color:#fff,junk"));
	}
}
