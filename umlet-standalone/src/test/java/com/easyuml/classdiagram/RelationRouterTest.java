package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;

public class RelationRouterTest {

	private static final Rectangle A = new Rectangle(20, 20, 100, 60);
	private static final Rectangle B = new Rectangle(200, 160, 80, 30);

	@Test
	public void straightEndpointsSitOnBorders() {
		List<Point> p = RelationRouter.straight(A, B, 0, 1, false);
		assertTrue(LayoutTestSupport.distanceToBorder(A, p.get(0)) < 1);
		assertTrue(LayoutTestSupport.distanceToBorder(B, p.get(1)) < 1);
		assertTrue(LayoutTestSupport.umletSticks(A, p.get(0)));
		assertTrue(LayoutTestSupport.umletSticks(B, p.get(1)));
	}

	/** #105 B8: 같은 위치의 두 상자. 끝점이 공통 중심이 아니라 각 상자 변 위에 있다. */
	@Test
	public void coincidentBoxesStillEndOnBorders() {
		Rectangle a = new Rectangle(100, 100, 80, 30);
		Rectangle b = new Rectangle(100, 100, 80, 30);
		List<Point> p = RelationRouter.straight(a, b, 0, 1, false);
		assertEquals("(180,115)", "(" + p.get(0).getX() + "," + p.get(0).getY() + ")");
		assertEquals("(100,115)", "(" + p.get(1).getX() + "," + p.get(1).getY() + ")");
		for (int k = 0; k < 2; k++) {
			List<Point> q = RelationRouter.straight(a, b, k, 2, false);
			assertTrue(LayoutTestSupport.distanceToBorder(a, q.get(0)) < 1);
			assertTrue(LayoutTestSupport.distanceToBorder(b, q.get(1)) < 1);
			assertTrue(LayoutTestSupport.umletSticks(a, q.get(0)));
			assertTrue(LayoutTestSupport.umletSticks(b, q.get(1)));
		}
	}

	/** #105 B8 리뷰: 겹치지 않는 상자의 끝점 반올림이 대체 방향 추가 전과 같다. */
	@Test
	public void separateBoxesKeepTheirEndpointsExactly() {
		Rectangle a = new Rectangle(0, 0, 80, 30);
		Rectangle b = new Rectangle(-115, 50, 80, 30);
		List<Point> p = RelationRouter.straight(a, b, 0, 1, false);
		assertEquals("(6,30)", "(" + p.get(0).getX() + "," + p.get(0).getY() + ")");
		assertEquals("(-40,50)", "(" + p.get(1).getX() + "," + p.get(1).getY() + ")");
	}

	/** #105 B8 리뷰: 같은 위치의 A → B와 B → A가 서로 다른 경로로 벌어진다. */
	@Test
	public void coincidentOppositeRelationsDoNotOverlap() {
		Rectangle a = new Rectangle(100, 100, 80, 30);
		Rectangle b = new Rectangle(100, 100, 80, 30);
		List<Point> ab = RelationRouter.straight(a, b, 0, 2, false);
		List<Point> ba = RelationRouter.straight(b, a, 1, 2, true);
		assertTrue(ab.get(0).getY() != ba.get(1).getY());
		for (List<Point> q : Arrays.asList(ab, ba)) {
			assertTrue(LayoutTestSupport.distanceToBorder(a, q.get(0)) < 1);
			assertTrue(LayoutTestSupport.distanceToBorder(b, q.get(1)) < 1);
		}
	}

	@Test
	public void verticalNeighboursMeetAtMiddles() {
		Rectangle top = new Rectangle(20, 20, 80, 40);
		Rectangle bottom = new Rectangle(20, 140, 80, 40);
		List<Point> p = RelationRouter.straight(top, bottom, 0, 1, false);
		assertEquals("(60,60)", "(" + p.get(0).getX() + "," + p.get(0).getY() + ")");
		assertEquals("(60,140)", "(" + p.get(1).getX() + "," + p.get(1).getY() + ")");
	}

	@Test
	public void parallelLinesAreSpreadAndStayOnBorders() {
		Rectangle top = new Rectangle(20, 20, 80, 40);
		Rectangle bottom = new Rectangle(20, 140, 80, 40);
		List<Point> first = RelationRouter.straight(top, bottom, 0, 2, false);
		List<Point> second = RelationRouter.straight(top, bottom, 1, 2, false);
		assertEquals(20, Math.abs(first.get(0).getX() - second.get(0).getX()));
		for (List<Point> p : Arrays.asList(first, second)) {
			assertTrue(LayoutTestSupport.distanceToBorder(top, p.get(0)) < 1);
			assertTrue(LayoutTestSupport.distanceToBorder(bottom, p.get(1)) < 1);
		}
	}

	@Test
	public void reversedLineOfSamePairDoesNotCollide() {
		Rectangle top = new Rectangle(20, 20, 80, 40);
		Rectangle bottom = new Rectangle(20, 140, 80, 40);
		List<Point> ab = RelationRouter.straight(top, bottom, 0, 2, false);
		List<Point> ba = RelationRouter.straight(bottom, top, 1, 2, true);
		assertNotEquals(ab.get(0).getX(), ba.get(1).getX());
	}

	@Test
	public void spreadIsClampedInsideSmallBoxes() {
		Rectangle left = new Rectangle(20, 20, 80, 30);
		Rectangle right = new Rectangle(200, 20, 80, 30);
		for (int k = 0; k < 5; k++) {
			List<Point> p = RelationRouter.straight(left, right, k, 5, false);
			assertTrue(LayoutTestSupport.distanceToBorder(left, p.get(0)) < 1);
			assertTrue(LayoutTestSupport.distanceToBorder(right, p.get(1)) < 1);
		}
	}

	@Test
	public void selfLoopStartsAndEndsOnBorder() {
		List<Point> p = RelationRouter.selfLoop(A, 0);
		assertEquals(5, p.size());
		assertTrue(LayoutTestSupport.umletSticks(A, p.get(0)));
		assertTrue(LayoutTestSupport.umletSticks(A, p.get(4)));
		for (int i = 1; i < 4; i++) {
			assertTrue(LayoutTestSupport.distanceToBorder(A, p.get(i)) >= 20);
		}
		assertTrue(RelationRouter.selfLoop(A, 1).get(1).getY() < p.get(1).getY());
	}

	@Test
	public void lollipopRunsRightFromBox() {
		List<Point> start = RelationRouter.lollipop(A, 0, true);
		assertEquals(160, start.get(0).getX());
		assertEquals(40, start.get(0).getY());
		assertEquals(120, start.get(1).getX());
		assertTrue(LayoutTestSupport.umletSticks(A, start.get(1)));
		assertFalse(LayoutTestSupport.umletSticks(A, start.get(0)));
		List<Point> end = RelationRouter.lollipop(A, 1, false);
		assertEquals(120, end.get(0).getX());
		assertEquals(70, end.get(0).getY());
	}

	@Test
	public void geometryIsRelativeAndGridAligned() {
		RelationRouter.Geometry g = RelationRouter.toRelationGeometry(Arrays.asList(new Point(63, 47), new Point(141, 155)));
		assertEquals(50, g.bounds.getX());
		assertEquals(30, g.bounds.getY());
		assertEquals(160 - 50, g.bounds.getWidth());
		assertEquals(170 - 30, g.bounds.getHeight());
		assertEquals("13;17;91;125", g.attributes);
	}
}
