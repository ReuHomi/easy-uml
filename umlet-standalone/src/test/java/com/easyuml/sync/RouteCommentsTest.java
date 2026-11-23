package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.easyuml.classdiagram.RelationRoute;
import com.easyuml.classdiagram.RelationRoute.Anchor;
import com.easyuml.classdiagram.RelationRoute.Side;
import com.easyuml.parser.model.Comment;
import com.easyuml.parser.model.Relation;

/** #45 2단계: 관계 ID와 `%% @route` 줄 읽기·쓰기. */
public class RouteCommentsTest {

	private static final String ID = "Animal Dog extension none solid 0";
	private static final RelationRoute ROUTE = new RelationRoute(new Anchor(Side.BOTTOM, 60),
			Arrays.asList(new Point(300, 200), new Point(300, -20)), new Anchor(Side.TOP, 40));

	private static Relation relation(int index, String from, String to, String fromEnd, String toEnd, String line) {
		return new Relation(index, from, to, fromEnd, toEnd, line, null, null, null, null);
	}

	@Test
	public void relationIdsAreTheBundleKeyAndTheOrdinalInCodeOrder() {
		List<Relation> relations = Arrays.asList(
				relation(0, "A", "B", "none", "dependency", "solid"),
				relation(1, "A", "B", "none", "dependency", "dotted"),
				relation(2, "A", "B", "none", "dependency", "solid"),
				relation(3, "B", "A", "dependency", "none", "solid"),
				relation(4, "IFoo", "C", "lollipop", "none", "solid"),
				relation(5, "A", "B", "none", "dependency", "solid"));
		Map<Integer, String> ids = RelationIds.of(relations);
		assertEquals("A B none dependency solid 0", ids.get(0));
		assertEquals("A B none dependency dotted 0", ids.get(1));
		assertEquals("A B none dependency solid 1", ids.get(2));
		assertEquals("방향을 바꿔 쓰면 다른 관계", "B A dependency none solid 0", ids.get(3));
		assertFalse("lollipop은 빠진다", ids.containsKey(4));
		assertEquals("A B none dependency solid 2", ids.get(5));
	}

	@Test
	public void writeThenReadGivesTheSameRoute() {
		String code = RouteComments.write("classDiagram\nclass Animal\n", ID, ROUTE);
		assertEquals("classDiagram\n%% @route Animal Dog extension none solid 0 bottom:60 300,200 300,-20 top:40\nclass Animal\n", code);
		assertEquals(ROUTE, RouteComments.read(code).get(ID));
	}

	@Test
	public void aRouteWithoutBendsKeepsMovedEndpoints() {
		RelationRoute straight = new RelationRoute(new Anchor(Side.RIGHT, 10), Collections.<Point> emptyList(), new Anchor(Side.LEFT, 5));
		String code = RouteComments.write("classDiagram\n", ID, straight);
		assertEquals("classDiagram\n%% @route Animal Dog extension none solid 0 right:10 left:5\n", code);
		assertEquals(straight, RouteComments.read(code).get(ID));
	}

	@Test
	public void newLinesGoAfterOtherRoutesThenAfterBoxCommentsThenAfterTheHeader() {
		String withLayout = RouteComments.write("classDiagram\n%% @layout A 0 0\n%% @size A 100 50\nclass A", ID, ROUTE);
		assertTrue(withLayout, withLayout.startsWith("classDiagram\n%% @layout A 0 0\n%% @size A 100 50\n%% @route "));
		String second = RouteComments.write(withLayout, "A B none none solid 0", ROUTE);
		String[] lines = second.split("\n");
		assertTrue(lines[3].startsWith("%% @route Animal"));
		assertTrue(lines[4].startsWith("%% @route A B"));
	}

	@Test
	public void anExistingLineKeepsItsIndentAndOnlyTheFirstValidLineChanges() {
		String code = "classDiagram\n  %%  @route   Animal Dog extension none solid 0 top:0 top:0\n%% @route Animal Dog extension none solid 0 left:1 left:1\nclass A";
		String written = RouteComments.write(code, ID, ROUTE);
		assertEquals("classDiagram\n  %%  @route   Animal Dog extension none solid 0 bottom:60 300,200 300,-20 top:40\n"
				+ "%% @route Animal Dog extension none solid 0 left:1 left:1\nclass A", written);
	}

	@Test
	public void nullRemovesEveryValidLineOfThatRelationOnly() {
		String code = "classDiagram\n%% @route Animal Dog extension none solid 0 top:0 top:0\n%% @route Animal Dog extension none solid 1 top:0 top:0\n"
				+ "%% @route Animal Dog extension none solid 0 left:1 left:1\n%% @route Animal Dog extension none solid 0 middle:1 top:0\nclass A";
		String removed = RouteComments.write(code, ID, null);
		assertEquals("classDiagram\n%% @route Animal Dog extension none solid 1 top:0 top:0\n%% @route Animal Dog extension none solid 0 middle:1 top:0\nclass A", removed);
		assertFalse(RouteComments.read(removed).containsKey(ID));
		assertEquals("없는 선을 지우면 그대로", code, RouteComments.write(code, "X Y none none solid 0", null));
	}

	@Test
	public void malformedLinesAreOrdinaryComments() {
		Map<String, RelationRoute> routes = RouteComments.read(Arrays.asList(
				new Comment("%% @route Animal Dog extension none solid 0 top:10", null),
				new Comment("%% @route Animal Dog extension none solid x top:10 top:10", null),
				new Comment("%% @route Animal Dog extension none solid 0 middle:10 top:10", null),
				new Comment("%% @route Animal Dog extension none solid 0 top:-1 top:10", null),
				new Comment("%% @route Animal Dog extension none solid 0 top:10 1.5,2 top:10", null),
				new Comment("%% @route Animal Dog extension none solid 0 top:10 99999999999,2 top:10", null),
				new Comment("%% @route Animal Dog extension none solid 0 top:1 5,5 top:2", null)));
		assertEquals(1, routes.size());
		assertEquals("top:1 5,5 top:2", routes.get(ID).toString());
	}

	@Test
	public void writeAllDoesSeveralAtOnceAndOtherBoxCommentsAreNotRoutes() {
		Map<String, RelationRoute> edits = new LinkedHashMap<String, RelationRoute>();
		edits.put(ID, ROUTE);
		edits.put("A B none none solid 0", null);
		String code = RouteComments.writeAll("classDiagram\n%% @route A B none none solid 0 top:1 top:1\n%% @layout A 10 20\nclass A", edits);
		assertEquals("classDiagram\n%% @route Animal Dog extension none solid 0 bottom:60 300,200 300,-20 top:40\n%% @layout A 10 20\nclass A", code);
		assertEquals(1, LayoutComments.readSource(code).size());
		assertTrue(BoxComments.readSizes(code).isEmpty());
	}

	@Test(expected = IllegalArgumentException.class)
	public void idsMustHaveSixFields() {
		RouteComments.write("classDiagram", "Animal Dog extension none solid", ROUTE);
	}
}
