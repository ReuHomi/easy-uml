package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.parser.model.Relation;

public class ClassLayouterTest {

	private static Relation rel(int i, String from, String to, String fromEnd, String toEnd) {
		return new Relation(i, from, to, fromEnd, toEnd, "solid", null, null, null, null);
	}

	private static Map<String, int[]> sizes(List<String> names, int w, int h) {
		Map<String, int[]> s = new HashMap<String, int[]>();
		for (String n : names) {
			s.put(n, new int[] { w, h });
		}
		return s;
	}

	@Test
	public void parentAboveChildAndCentered() {
		List<String> names = Arrays.asList("Animal", "Dog", "Cat");
		List<Relation> r = Arrays.asList(rel(0, "Animal", "Dog", "extension", "none"), rel(1, "Animal", "Cat", "extension", "none"));
		Map<String, Point> p = ClassLayouter.layout(names, sizes(names, 80, 40), r, null);
		assertEquals(20, p.get("Animal").getY());
		assertEquals(20 + 40 + 80, p.get("Dog").getY());
		assertEquals(20, p.get("Dog").getX());
		assertEquals(20 + 80 + 60, p.get("Cat").getX());
		// 위층 너비 80, 아래층 220 → (220 - 80) / 2 = 70
		assertEquals(20 + 70, p.get("Animal").getX());
	}

	@Test
	public void edgeRulesPickTheTopSide() {
		List<String> names = Arrays.asList("A", "B");
		assertTopIs("B", rel(0, "A", "B", "none", "extension"));
		assertTopIs("A", rel(0, "A", "B", "composition", "none"));
		assertTopIs("B", rel(0, "A", "B", "none", "aggregation"));
		assertTopIs("A", rel(0, "A", "B", "none", "dependency"));
		assertTopIs("B", rel(0, "A", "B", "dependency", "none"));
		assertTopIs("A", rel(0, "A", "B", "none", "none"));
		assertEquals(2, names.size());
	}

	private static void assertTopIs(String top, Relation r) {
		List<String> names = Arrays.asList("A", "B");
		Map<String, Point> p = ClassLayouter.layout(names, sizes(names, 80, 30), Arrays.asList(r), "TB");
		String bottom = top.equals("A") ? "B" : "A";
		assertTrue(r.getFromEnd() + "/" + r.getToEnd(), p.get(top).getY() < p.get(bottom).getY());
	}

	@Test
	public void cycleIsBrokenDeterministically() {
		List<String> names = Arrays.asList("A", "B", "C");
		List<Relation> r = Arrays.asList(rel(0, "A", "B", "none", "none"), rel(1, "B", "C", "none", "none"), rel(2, "C", "A", "none", "none"));
		Map<String, Point> first = ClassLayouter.layout(names, sizes(names, 80, 30), r, null);
		Map<String, Point> second = ClassLayouter.layout(names, sizes(names, 80, 30), r, null);
		assertEquals(first.toString(), second.toString());
		assertTrue(first.get("A").getY() < first.get("B").getY());
		assertTrue(first.get("B").getY() < first.get("C").getY());
	}

	@Test
	public void isolatedClassesGoToTheEndOfFirstLayer() {
		List<String> names = Arrays.asList("Lonely", "Parent", "Child");
		List<Relation> r = Arrays.asList(rel(0, "Parent", "Child", "extension", "none"));
		Map<String, Point> p = ClassLayouter.layout(names, sizes(names, 80, 30), r, null);
		assertEquals(p.get("Parent").getY(), p.get("Lonely").getY());
		assertTrue(p.get("Parent").getX() < p.get("Lonely").getX());
	}

	@Test
	public void directionsFlipAndRotate() {
		List<String> names = Arrays.asList("A", "B");
		List<Relation> r = Arrays.asList(rel(0, "A", "B", "extension", "none"));
		Map<String, int[]> s = sizes(names, 100, 40);
		Map<String, Point> bt = ClassLayouter.layout(names, s, r, "BT");
		assertTrue(bt.get("A").getY() > bt.get("B").getY());
		Map<String, Point> lr = ClassLayouter.layout(names, s, r, "LR");
		assertEquals(lr.get("A").getY(), lr.get("B").getY());
		assertEquals(20 + 100 + 80, lr.get("B").getX());
		Map<String, Point> rl = ClassLayouter.layout(names, s, r, "RL");
		assertTrue(rl.get("A").getX() > rl.get("B").getX());
	}

	@Test
	public void barycenterReducesCrossings() {
		// 위층 P1, P2 / 아래층 모델 순서 C2, C1이지만 P1-C1, P2-C2라 C1이 왼쪽으로 와야 교차가 없음
		List<String> names = Arrays.asList("P1", "P2", "C2", "C1");
		List<Relation> r = Arrays.asList(rel(0, "P1", "C1", "extension", "none"), rel(1, "P2", "C2", "extension", "none"));
		Map<String, Point> p = ClassLayouter.layout(names, sizes(names, 80, 30), r, null);
		assertTrue(p.get("C1").getX() < p.get("C2").getX());
	}

	@Test
	public void noOverlapAndGridAlignedForManyShapes() {
		List<String> names = new ArrayList<String>();
		List<Relation> r = new ArrayList<Relation>();
		Map<String, int[]> s = new HashMap<String, int[]>();
		for (int i = 0; i < 12; i++) {
			names.add("N" + i);
			s.put("N" + i, new int[] { 80 + 10 * (i % 5), 30 + 10 * (i % 4) });
			if (i > 0) {
				r.add(rel(i - 1, "N" + (i - 1) / 2, "N" + i, "extension", "none"));
			}
		}
		for (String dir : new String[] { "TB", "BT", "LR", "RL" }) {
			Map<String, Point> p = ClassLayouter.layout(names, s, r, dir);
			for (String a : names) {
				assertEquals(0, p.get(a).getX() % 10);
				assertEquals(0, p.get(a).getY() % 10);
				assertTrue(p.get(a).getX() >= 20 && p.get(a).getY() >= 20);
				for (String b : names) {
					if (!a.equals(b)) {
						assertFalse(dir + " " + a + " " + b, LayoutTestSupport.overlaps(box(p, s, a), box(p, s, b)));
					}
				}
			}
		}
	}

	private static Rectangle box(Map<String, Point> p, Map<String, int[]> s, String n) {
		return new Rectangle(p.get(n).getX(), p.get(n).getY(), s.get(n)[0], s.get(n)[1]);
	}
}
