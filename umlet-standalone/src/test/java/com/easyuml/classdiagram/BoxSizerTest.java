package com.easyuml.classdiagram;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BoxSizerTest {

	private static final TextMeasurer M = LayoutTestSupport.FAKE;

	/** #105 B8: 아주 큰 값에서 int overflow로 음수가 되지 않는다. */
	@Test
	public void hugeValuesDoNotOverflow() {
		assertEquals(2147483640, BoxSizer.ceil10(Integer.MAX_VALUE));
		assertEquals(-2147483640, BoxSizer.ceil10(Integer.MIN_VALUE));
		assertEquals(310, BoxSizer.ceil10(301));
		int side = BoxSizer.manualSide(Integer.MAX_VALUE);
		assertTrue(side > 0);
		assertTrue(side <= BoxSizer.MAX_SIDE);
		assertEquals(310, BoxSizer.manualSide(301));
	}

	@Test
	public void nameOnlyBoxIsMinimum() {
		// 높이: 5 + 1·19 - 3 + 5 = 26 → 30
		assertArrayEquals(new int[] { 80, 30 }, BoxSizer.size("*Dog*", M));
	}

	@Test
	public void membersAddLinesAndSeparators() {
		String panel = "*Animal*\n--\n+String name\n-int age\n--\n+eat(food) void";
		// 너비: "+eat(food) void" 15자·8 = 120 + 10 + 10 = 140
		// 높이: 5 + 4·19 + 2·5 - 3 + 5 = 93 → 100
		assertArrayEquals(new int[] { 140, 100 }, BoxSizer.size(panel, M));
	}

	@Test
	public void settingLinesDoNotCount() {
		assertArrayEquals(BoxSizer.size("*Dog*\n--\n--\n+bark() void", M), BoxSizer.size("*Dog*\n--\n--\n+bark() void\nbg=#ff99ff\nfg=#333333", M));
	}

	@Test
	public void resultIsMultipleOfTen() {
		for (int n = 1; n < 30; n++) {
			StringBuilder sb = new StringBuilder("*N*");
			for (int i = 0; i < n; i++) {
				sb.append("\n").append(new String(new char[n]).replace('\0', 'x'));
			}
			int[] size = BoxSizer.size(sb.toString(), M);
			assertEquals(0, size[0] % 10);
			assertEquals(0, size[1] % 10);
		}
	}

	@Test
	public void fontMeasurerGivesPlausibleSizes() {
		TextMeasurer font = new FontTextMeasurer();
		assertTrue(font.lineHeight() > 10 && font.lineHeight() < 25);
		assertTrue(font.width("*Animal*") > font.width("Animal"));
		assertEquals(0, font.width(""), 0);
	}
}
