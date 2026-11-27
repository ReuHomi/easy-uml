package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.FakeMermaidParser;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.model.ClassModel;

/** #45: 손으로 정한 크기(`%% @size`)와 글자 크기(`%% @font`)를 받는 ClassDiagramConverter.convert의 Ensures. */
public class ManualSizeAndFontTest {

	private static Map<String, String[]> examples;
	private static MermaidParser parser;

	@BeforeClass
	public static void setUp() {
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		parser = FakeMermaidParser.fromRepository();
	}

	private static ClassModel model(String example) {
		return parser.parse(examples.get(example)[0]).getClassModel();
	}

	@Test
	public void withoutSizesAndFontsTheResultIsUnchanged() {
		for (String ex : new String[] { "01-class-basic", "02-class-relations", "04-class-extras", "10-class-lollipop" }) {
			ClassLayout plain = ClassDiagramConverter.convert(model(ex), null, null, LayoutTestSupport.FAKE);
			ClassLayout empty = ClassDiagramConverter.convert(model(ex), null, Collections.<String, int[]> emptyMap(),
					Collections.<String, Integer> emptyMap(), null, LayoutTestSupport.FAKE);
			assertEquals(ex, plain.getElements().toString(), empty.getElements().toString());
		}
	}

	@Test
	public void aLargerManualSizeIsUsedAsIs() {
		ClassModel m = model("01-class-basic");
		Rectangle natural = ClassDiagramConverter.convert(m, null, null, LayoutTestSupport.FAKE).find("class:Animal").getBounds();
		Map<String, int[]> sizes = Collections.singletonMap("Animal", new int[] { natural.getWidth() + 100, natural.getHeight() + 40 });
		Rectangle box = ClassDiagramConverter.convert(m, null, sizes, null, null, LayoutTestSupport.FAKE).find("class:Animal").getBounds();
		assertEquals(natural.getWidth() + 100, box.getWidth());
		assertEquals(natural.getHeight() + 40, box.getHeight());
	}

	@Test
	public void aManualSizeSmallerThanTheContentGrowsToFit() {
		ClassModel m = model("01-class-basic");
		Rectangle natural = ClassDiagramConverter.convert(m, null, null, LayoutTestSupport.FAKE).find("class:Animal").getBounds();
		Map<String, int[]> sizes = Collections.singletonMap("Animal", new int[] { 10, 10 });
		Rectangle box = ClassDiagramConverter.convert(m, null, sizes, null, null, LayoutTestSupport.FAKE).find("class:Animal").getBounds();
		assertEquals(natural.getWidth(), box.getWidth());
		assertEquals(natural.getHeight(), box.getHeight());
	}

	/** #105 B8 리뷰: 아주 큰 `@font`(`%% @font Animal 2147483647`)에서 상자 크기가 제한되고 배치 좌표가 넘치지 않는다. */
	@Test
	public void aHugeFontDoesNotOverflowTheLayout() {
		ClassModel m = model("01-class-basic");
		Map<String, Integer> fonts = Collections.singletonMap("Animal", Integer.MAX_VALUE);
		ClassLayout layout = ClassDiagramConverter.convert(m, null, null, fonts, null, LayoutTestSupport.FAKE);
		Rectangle animal = layout.find("class:Animal").getBounds();
		Rectangle dog = layout.find("class:Dog").getBounds();
		assertTrue(animal.toString(), animal.getWidth() > 0 && animal.getWidth() <= BoxSizer.MAX_SIDE);
		assertTrue(animal.toString(), animal.getHeight() > 0 && animal.getHeight() <= BoxSizer.MAX_SIDE);
		assertTrue(dog.toString(), dog.getX() >= 0 && dog.getY() >= 0);
		assertTrue(dog + " / " + animal, dog.getY() >= animal.getY() + animal.getHeight() || dog.getX() >= animal.getX() + animal.getWidth()
				|| dog.getY() + dog.getHeight() <= animal.getY() || dog.getX() + dog.getWidth() <= animal.getX());
	}

	/** #105 B8: `%% @size A 2147483647 30`이 기본 크기로 돌아가지 않고 최대값으로 제한된다. */
	@Test
	public void aHugeManualSizeIsCappedNotLost() {
		ClassModel m = model("01-class-basic");
		Map<String, int[]> sizes = Collections.singletonMap("Animal", new int[] { Integer.MAX_VALUE, 30 });
		ClassLayout layout = ClassDiagramConverter.convert(m, null, sizes, null, null, LayoutTestSupport.FAKE);
		assertEquals(BoxSizer.MAX_SIDE, layout.find("class:Animal").getBounds().getWidth());
	}

	@Test
	public void manualSizesAreRoundedUpToTheGrid() {
		ClassModel m = model("01-class-basic");
		Map<String, int[]> sizes = Collections.singletonMap("Animal", new int[] { 301, 155 });
		Rectangle box = ClassDiagramConverter.convert(m, null, sizes, null, null, LayoutTestSupport.FAKE).find("class:Animal").getBounds();
		assertEquals(310, box.getWidth());
		assertEquals(160, box.getHeight());
	}

	@Test
	public void aManualSizeWinsOverAWiderPreviousBoxSoShrinkingSticks() {
		ClassModel m = model("01-class-basic");
		Map<String, Point> fixed = Collections.singletonMap("Animal", new Point(100, 100));
		Map<String, int[]> wide = Collections.singletonMap("Animal", new int[] { 400, 200 });
		ClassLayout previous = ClassDiagramConverter.convert(m, fixed, wide, null, null, LayoutTestSupport.FAKE);
		assertEquals(400, previous.find("class:Animal").getBounds().getWidth());

		Map<String, int[]> narrow = Collections.singletonMap("Animal", new int[] { 250, 200 });
		assertEquals("고정 위치가 있어도", 250, ClassDiagramConverter.convert(m, fixed, narrow, null, previous, LayoutTestSupport.FAKE)
				.find("class:Animal").getBounds().getWidth());
		assertEquals("이전 배치만 있어도", 250, ClassDiagramConverter.convert(m, null, narrow, null, previous, LayoutTestSupport.FAKE)
				.find("class:Animal").getBounds().getWidth());
		assertEquals("크기 주석이 없으면 이전 너비를 지킨다(기존 규칙)", 400, ClassDiagramConverter.convert(m, null, null, null, previous, LayoutTestSupport.FAKE)
				.find("class:Animal").getBounds().getWidth());
	}

	@Test
	public void aFontSizeIsAddedToThePanelAndTheBoxGrowsWithIt() {
		ClassModel m = model("04-class-extras");
		ElementSpec plain = ClassDiagramConverter.convert(m, null, null, LayoutTestSupport.FAKE).find("class:Dog");
		Map<String, Integer> fonts = new HashMap<String, Integer>();
		fonts.put("Dog", 28);
		ElementSpec big = ClassDiagramConverter.convert(m, null, null, fonts, null, LayoutTestSupport.FAKE).find("class:Dog");
		assertEquals(plain.getPanelAttributes() + "\nfontsize=28", big.getPanelAttributes());
		assertTrue("글자가 두 배면 상자도 커진다: " + plain.getBounds() + " → " + big.getBounds(),
				big.getBounds().getWidth() > plain.getBounds().getWidth() && big.getBounds().getHeight() > plain.getBounds().getHeight());
		assertEquals("기본 크기 14는 줄을 더하지만 크기는 같다", plain.getBounds().getWidth(), ClassDiagramConverter.convert(m, null, null,
				Collections.singletonMap("Dog", 14), null, LayoutTestSupport.FAKE).find("class:Dog").getBounds().getWidth());
	}

	@Test
	public void boxSizerIgnoresTheFontSizeLine() {
		int[] a = BoxSizer.size("*Dog*\n--\n--\n+bark() void", LayoutTestSupport.FAKE);
		int[] b = BoxSizer.size("*Dog*\n--\n--\n+bark() void\nfontsize=20", LayoutTestSupport.FAKE);
		assertEquals(a[0], b[0]);
		assertEquals(a[1], b[1]);
	}

	@Test
	public void scaledMeasurerScalesWidthAndLineHeight() {
		TextMeasurer scaled = ScaledTextMeasurer.of(LayoutTestSupport.FAKE, 28);
		assertEquals(LayoutTestSupport.FAKE.width("abc") * 2, scaled.width("abc"), 1e-9);
		assertEquals(LayoutTestSupport.FAKE.lineHeight() * 2, scaled.lineHeight(), 1e-9);
		assertTrue(ScaledTextMeasurer.of(LayoutTestSupport.FAKE, null) == LayoutTestSupport.FAKE);
	}

	@Test
	public void cssGrayNamesBecomeUmletNames() {
		assertEquals("dark_gray", ColorText.toUmletColor("darkgray"));
		assertEquals("light_gray", ColorText.toUmletColor("LightGrey"));
		assertEquals("gray", ColorText.toUmletColor("grey"));
		assertEquals("red", ColorText.toUmletColor("red"));
	}
}
