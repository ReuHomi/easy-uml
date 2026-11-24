package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.classdiagram.RelationRoute.Anchor;
import com.easyuml.classdiagram.RelationRoute.Side;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.FakeMermaidParser;
import com.easyuml.parser.model.ClassModel;

/** #45 2단계: 연결선 경로의 끝점(변·거리)과 꺾임점(절대 좌표), 변환기에 경로 넣기. */
public class RelationRouteTest {

	private static final Rectangle BOX = new Rectangle(100, 100, 120, 60);

	@Test
	public void pointsOnEachSideGetThatSideAndTheDistanceFromItsStart() {
		assertEquals(new Anchor(Side.TOP, 30), RelationRoute.anchorOf(BOX, new Point(130, 100)));
		assertEquals(new Anchor(Side.BOTTOM, 120), RelationRoute.anchorOf(BOX, new Point(220, 160)));
		assertEquals(new Anchor(Side.LEFT, 40), RelationRoute.anchorOf(BOX, new Point(100, 140)));
		assertEquals(new Anchor(Side.RIGHT, 10), RelationRoute.anchorOf(BOX, new Point(220, 110)));
		assertEquals("모서리는 위 변이 먼저", new Anchor(Side.TOP, 0), RelationRoute.anchorOf(BOX, new Point(100, 100)));
		assertEquals("테두리 1px 안쪽도 같은 변", new Anchor(Side.BOTTOM, 60), RelationRoute.anchorOf(BOX, new Point(160, 159)));
	}

	@Test
	public void aDetachedEndpointSnapsToTheNearestSide() {
		assertEquals(new Anchor(Side.LEFT, 20), RelationRoute.anchorOf(BOX, new Point(40, 120)));
		assertEquals(new Anchor(Side.BOTTOM, 120), RelationRoute.anchorOf(BOX, new Point(400, 300)));
		assertEquals(new Anchor(Side.TOP, 0), RelationRoute.anchorOf(BOX, new Point(60, 30)));
	}

	@Test
	public void aDistanceLongerThanAShrunkSideStopsAtItsEnd() {
		Rectangle small = new Rectangle(100, 100, 50, 30);
		assertEquals(new Point(150, 100), RelationRoute.pointOf(small, new Anchor(Side.TOP, 90)));
		assertEquals(new Point(150, 130), RelationRoute.pointOf(small, new Anchor(Side.RIGHT, 45)));
		assertEquals(new Point(100, 115), RelationRoute.pointOf(small, new Anchor(Side.LEFT, 15)));
	}

	@Test
	public void endpointsFollowTheBoxesButBendsStay() {
		Rectangle to = new Rectangle(400, 300, 80, 40);
		List<Point> drawn = Arrays.asList(new Point(160, 160), new Point(160, 250), new Point(440, 250), new Point(440, 300));
		RelationRoute route = RelationRoute.of(BOX, drawn, to);
		assertEquals("bottom:60 160,250 440,250 top:40", route.toString());
		assertEquals(drawn.toString(), route.points(BOX, to).toString());

		Rectangle moved = new Rectangle(500, 320, 80, 40);
		List<Point> after = route.points(BOX, moved);
		assertEquals(new Point(540, 320).toString(), after.get(3).toString());
		assertEquals("꺾임점은 그대로", new Point(440, 250).toString(), after.get(2).toString());
		assertEquals("상자만 옮기면 경로는 같다", route, RelationRoute.of(BOX, after, moved));
	}

	@Test
	public void equalityAndSameBends() {
		RelationRoute a = new RelationRoute(new Anchor(Side.TOP, 10), Arrays.asList(new Point(1, 2)), new Anchor(Side.LEFT, 0));
		RelationRoute b = new RelationRoute(new Anchor(Side.TOP, 10), Arrays.asList(new Point(1, 2)), new Anchor(Side.LEFT, 0));
		RelationRoute c = new RelationRoute(new Anchor(Side.BOTTOM, 10), Arrays.asList(new Point(1, 2)), new Anchor(Side.LEFT, 5));
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
		assertFalse(a.equals(c));
		assertTrue("끝점만 다르면 꺾임점은 같다", a.sameBends(c));
		assertFalse(a.sameBends(new RelationRoute(a.getFrom(), Collections.<Point> emptyList(), a.getTo())));
	}

	@Test(expected = IllegalArgumentException.class)
	public void negativeDistancesAreRejected() {
		new Anchor(Side.TOP, -1);
	}

	@Test
	public void theConverterDrawsTheRouteAndKeepsOtherLinesAsBefore() {
		ClassModel model = FakeMermaidParser.fromRepository().parse(ExampleFiles.load(ExampleFiles.locateDirectory()).get("02-class-relations")[0]).getClassModel();
		ClassLayout plain = ClassDiagramConverter.convert(model, null, null, LayoutTestSupport.FAKE);
		assertEquals("경로가 없으면 이전과 같다", plain.getElements().toString(),
				ClassDiagramConverter.convert(model, null, null, null, Collections.<Integer, RelationRoute> emptyMap(), null, LayoutTestSupport.FAKE).getElements().toString());

		Rectangle owner = plain.find("class:Owner").getBounds();
		Rectangle pet = plain.find("class:Pet").getBounds();
		RelationRoute route = new RelationRoute(new Anchor(Side.RIGHT, 10), Arrays.asList(new Point(owner.getX() + owner.getWidth() + 200, owner.getY() + 10)),
				new Anchor(Side.RIGHT, 20));
		Map<Integer, RelationRoute> routes = Collections.singletonMap(0, route);
		ClassLayout routed = ClassDiagramConverter.convert(model, null, null, null, routes, null, LayoutTestSupport.FAKE);

		ElementSpec line = routed.find("relation:0");
		List<Point> expected = route.points(owner, pet);
		Rectangle b = line.getBounds();
		String[] parts = line.getAdditionalAttributes().split(";");
		assertEquals(expected.size() * 2, parts.length);
		for (int i = 0; i < expected.size(); i++) {
			assertEquals(expected.get(i).getX(), b.getX() + Integer.parseInt(parts[2 * i]));
			assertEquals(expected.get(i).getY(), b.getY() + Integer.parseInt(parts[2 * i + 1]));
		}
		for (ElementSpec spec : plain.getElements()) {
			if (!spec.getKey().equals("relation:0")) {
				assertEquals("다른 선과 상자는 그대로: " + spec.getKey(), spec.toString(), routed.find(spec.getKey()).toString());
			}
		}
	}
}
