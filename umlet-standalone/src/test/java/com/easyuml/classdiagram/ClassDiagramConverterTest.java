package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.FakeMermaidParser;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.Relation;

/** 공개 함수 ClassDiagramConverter.convert의 Ensures를 약속 예시로 확인한다. */
public class ClassDiagramConverterTest {

	private static final String[] CLASS_EXAMPLES = { "01-class-basic", "02-class-relations", "03-class-duplicate", "04-class-extras", "05-class-namespace", "10-class-lollipop", "11-class-inline-style" };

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

	private static ClassLayout convert(String example) {
		return ClassDiagramConverter.convert(model(example), null, null, LayoutTestSupport.FAKE);
	}

	@Test
	public void everyClassAndDrawableRelationGetsOneElementInOrder() {
		for (String ex : CLASS_EXAMPLES) {
			ClassModel m = model(ex);
			ClassLayout layout = convert(ex);
			List<String> expected = new ArrayList<String>();
			for (ClassNode c : m.getClasses()) {
				expected.add("class:" + c.getName());
			}
			for (Relation r : m.getRelations()) {
				expected.add("relation:" + r.getIndex());
			}
			List<String> actual = new ArrayList<String>();
			for (ElementSpec e : layout.getElements()) {
				actual.add(e.getKey());
				assertEquals(ex, e.getKey().startsWith("class:") ? ElementId.UMLClass : ElementId.Relation, e.getId());
			}
			assertEquals(ex, expected, actual);
		}
	}

	@Test
	public void panelTextsComeFromTheBuilders() {
		ClassLayout layout = convert("04-class-extras");
		assertEquals("*Dog*\n--\n--\n+bark() void\nbg=#ff99ff", layout.find("class:Dog").getPanelAttributes());
		assertEquals("lt=->\nm1=1\nm2=*\n소유", convert("02-class-relations").find("relation:0").getPanelAttributes());
	}

	@Test
	public void boundsAreGridAlignedAndBoxesDoNotOverlap() {
		for (String ex : CLASS_EXAMPLES) {
			List<Rectangle> boxes = new ArrayList<Rectangle>();
			for (ElementSpec e : convert(ex).getElements()) {
				Rectangle b = e.getBounds();
				assertEquals(ex + " " + e, 0, b.getWidth() % 10);
				assertEquals(ex + " " + e, 0, b.getHeight() % 10);
				if (e.getId() == ElementId.UMLClass) {
					for (Rectangle other : boxes) {
						assertFalse(ex + " " + e, LayoutTestSupport.overlaps(b, other));
					}
					boxes.add(b);
				}
				else {
					assertEquals(ex + " " + e, 0, b.getX() % 10);
					assertEquals(ex + " " + e, 0, b.getY() % 10);
				}
			}
		}
	}

	@Test
	public void relationEndsStickToTheirBoxesInUmlet() {
		for (String ex : CLASS_EXAMPLES) {
			ClassModel m = model(ex);
			ClassLayout layout = convert(ex);
			for (Relation r : m.getRelations()) {
				List<Point> points = LayoutTestSupport.absolutePoints(layout.find("relation:" + r.getIndex()));
				assertEnd(ex, layout, r.getFrom(), r.getFromEnd(), points.get(0));
				assertEnd(ex, layout, r.getTo(), r.getToEnd(), points.get(points.size() - 1));
			}
		}
	}

	private static void assertEnd(String ex, ClassLayout layout, String name, String end, Point p) {
		ElementSpec box = layout.find("class:" + name);
		if ("lollipop".equals(end)) {
			assertNull(ex + " " + name, box);
			return;
		}
		assertNotNull(ex + " " + name, box);
		assertTrue(ex + " " + name + " " + p, LayoutTestSupport.distanceToBorder(box.getBounds(), p) < 1);
		assertTrue(ex + " " + name + " " + p, LayoutTestSupport.umletSticks(box.getBounds(), p));
	}

	@Test
	public void example01ParentIsAboveChild() {
		ClassLayout layout = convert("01-class-basic");
		assertTrue(layout.find("class:Animal").getBounds().getY() < layout.find("class:Dog").getBounds().getY());
	}

	@Test
	public void example03DuplicateLinesAreSpread() {
		ClassLayout layout = convert("03-class-duplicate");
		Point a = LayoutTestSupport.absolutePoints(layout.find("relation:0")).get(0);
		Point b = LayoutTestSupport.absolutePoints(layout.find("relation:1")).get(0);
		assertTrue(Math.hypot(a.getX() - b.getX(), a.getY() - b.getY()) >= 19);
	}

	@Test
	public void example10LollipopHasNoInterfaceBox() {
		ClassLayout layout = convert("10-class-lollipop");
		assertNull(layout.find("class:Drivable"));
		assertNull(layout.find("class:Serializable"));
		Rectangle car = layout.find("class:Car").getBounds();
		List<Point> first = LayoutTestSupport.absolutePoints(layout.find("relation:0"));
		assertEquals(car.getX() + car.getWidth() + 40, first.get(0).getX());
		List<Point> second = LayoutTestSupport.absolutePoints(layout.find("relation:1"));
		assertEquals(car.getX() + car.getWidth() + 40, second.get(1).getX());
		assertTrue(second.get(1).getY() > first.get(0).getY());
	}

	@Test
	public void sameInputGivesSameLayout() {
		for (String ex : CLASS_EXAMPLES) {
			assertEquals(ex, convert(ex).getElements().toString(), convert(ex).getElements().toString());
		}
	}

	@Test
	public void fixedPositionsWin() {
		Map<String, Point> fixed = new HashMap<String, Point>();
		fixed.put("Dog", new Point(500, 300));
		ClassLayout layout = ClassDiagramConverter.convert(model("01-class-basic"), fixed, null, LayoutTestSupport.FAKE);
		Rectangle dog = layout.find("class:Dog").getBounds();
		assertEquals(500, dog.getX());
		assertEquals(300, dog.getY());
		Point end = LayoutTestSupport.absolutePoints(layout.find("relation:0")).get(1);
		assertTrue(LayoutTestSupport.umletSticks(dog, end));
	}

	@Test
	public void previousPositionsAndWidthsAreKept() {
		ClassModel m = model("01-class-basic");
		List<ElementSpec> moved = new ArrayList<ElementSpec>();
		for (ElementSpec e : ClassDiagramConverter.convert(m, null, null, LayoutTestSupport.FAKE).getElements()) {
			if (e.getKey().equals("class:Dog")) {
				e = new ElementSpec(e.getKey(), e.getId(), new Rectangle(400, 400, 200, 30), e.getPanelAttributes(), "");
			}
			moved.add(e);
		}
		ClassLayout again = ClassDiagramConverter.convert(m, Collections.<String, Point> emptyMap(), new ClassLayout(moved), LayoutTestSupport.FAKE);
		Rectangle dog = again.find("class:Dog").getBounds();
		assertEquals(400, dog.getX());
		assertEquals(400, dog.getY());
		assertEquals(200, dog.getWidth());
	}

	@Test
	public void newClassAfterPreviousGoesRightOfKeptBoxes() {
		ClassModel m = model("01-class-basic");
		List<ElementSpec> withoutDog = new ArrayList<ElementSpec>();
		for (ElementSpec e : ClassDiagramConverter.convert(m, null, null, LayoutTestSupport.FAKE).getElements()) {
			if (!e.getKey().equals("class:Dog")) {
				withoutDog.add(e);
			}
		}
		ClassLayout before = new ClassLayout(withoutDog);
		ClassLayout after = ClassDiagramConverter.convert(m, null, before, LayoutTestSupport.FAKE);
		Rectangle animal = after.find("class:Animal").getBounds();
		assertEquals(before.find("class:Animal").getBounds().getX(), animal.getX());
		Rectangle dog = after.find("class:Dog").getBounds();
		assertEquals(animal.getX() + animal.getWidth() + 60, dog.getX());
		assertTrue(LayoutTestSupport.umletSticks(dog, LayoutTestSupport.absolutePoints(after.find("relation:0")).get(1)));
	}

	@Test
	public void realFontMeasurerAlsoWorks() {
		ClassLayout layout = ClassDiagramConverter.convert(model("02-class-relations"), null, null, new FontTextMeasurer());
		assertEquals(12 + 6, layout.getElements().size());
	}
}
