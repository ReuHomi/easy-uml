package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;

public class CanvasMovesTest {

	@Test
	public void layoutNameTakesClassAndParticipantBoxes() {
		assertEquals("Animal", CanvasMoves.layoutName("class:Animal"));
		assertEquals("Alice", CanvasMoves.layoutName("participant:Alice"));
	}

	@Test
	public void layoutNameIgnoresOtherElements() {
		assertNull(CanvasMoves.layoutName(null));
		assertNull(CanvasMoves.layoutName("relation:0"));
		assertNull(CanvasMoves.layoutName("lifeline:Alice"));
		assertNull(CanvasMoves.layoutName("message:3"));
		assertNull(CanvasMoves.layoutName("class:"));
		assertNull(CanvasMoves.layoutName("class:Two Words"));
		assertNull(CanvasMoves.layoutName("Animal"));
	}

	@Test
	public void toLayoutPointAtDefaultZoomOnlyAddsOrigin() {
		assertPoint(CanvasMoves.toLayoutPoint(120, 80, 10, 0, 0), 120, 80);
		assertPoint(CanvasMoves.toLayoutPoint(120, 80, 10, -40, 30), 80, 110);
	}

	@Test
	public void toLayoutPointUndoesZoom() {
		// 확대 200%(grid 20): 화면 240px == 100% 기준 120px
		assertPoint(CanvasMoves.toLayoutPoint(240, 160, 20, 0, 0), 120, 80);
		// 확대 50%(grid 5): 화면 60px == 100% 기준 120px, 원점 보정은 확대 뒤에 더함
		assertPoint(CanvasMoves.toLayoutPoint(60, -10, 5, 10, 10), 130, -10);
		// 나누어떨어지지 않으면 가까운 정수
		assertPoint(CanvasMoves.toLayoutPoint(13, 17, 12, 0, 0), 11, 14);
	}

	@Test(expected = IllegalArgumentException.class)
	public void toLayoutPointRejectsNonPositiveGrid() {
		CanvasMoves.toLayoutPoint(0, 0, 0, 0, 0);
	}

	@Test
	public void movedKeepsOnlyChangedKnownBoxesInAfterOrder() {
		Map<String, Point> before = positions("A", 0, 0, "B", 100, 0, "C", 200, 0);
		Map<String, Point> after = positions("C", 200, 10, "A", 0, 0, "B", 130, 0, "New", 300, 0);

		Map<String, Point> moved = CanvasMoves.moved(before, after);

		assertEquals(Arrays.asList("C", "B"), Arrays.asList(moved.keySet().toArray()));
		assertPoint(moved.get("C"), 200, 10);
		assertPoint(moved.get("B"), 130, 0);
	}

	@Test
	public void movedIsEmptyWhenNothingChanged() {
		Map<String, Point> same = positions("A", 10, 20);
		assertTrue(CanvasMoves.moved(same, positions("A", 10, 20)).isEmpty());
	}

	@Test
	public void writeAllRecordsEveryMove() {
		String source = "classDiagram\n%% @layout A 0 0\nclass A\nclass B\n";
		Map<String, Point> moves = positions("A", 40, 50, "B", -10, 70);

		String result = CanvasMoves.writeAll(source, moves);

		assertEquals("classDiagram\n%% @layout A 40 50\n%% @layout B -10 70\nclass A\nclass B\n", result);
		Map<String, Point> read = LayoutComments.readSource(result);
		for (Map.Entry<String, Point> move : moves.entrySet()) {
			assertPoint(read.get(move.getKey()), move.getValue().getX(), move.getValue().getY());
		}
	}

	@Test
	public void writeAllWithSequenceHeader() {
		String result = CanvasMoves.writeAll("sequenceDiagram\nAlice->>Bob: hi\n", positions("Bob", 300, 20));
		assertEquals("sequenceDiagram\n%% @layout Bob 300 20\nAlice->>Bob: hi\n", result);
	}

	@Test
	public void writeAllWithoutMovesReturnsSource() {
		String source = "classDiagram\nclass A\n";
		assertSame(source, CanvasMoves.writeAll(source, new LinkedHashMap<String, Point>()));
	}

	@Test
	public void canvasToCodeRoundTrip() {
		// 화면 확대 200%에서 Animal을 옮긴 뒤, 코드에서 다시 읽으면 같은 위치
		Map<String, Point> before = positions("Animal", 120, 80);
		Map<String, Point> after = new LinkedHashMap<String, Point>();
		after.put("Animal", CanvasMoves.toLayoutPoint(500, 200, 20, 0, 0));

		String code = CanvasMoves.writeAll("classDiagram\nclass Animal\n", CanvasMoves.moved(before, after));

		assertPoint(LayoutComments.readSource(code).get("Animal"), 250, 100);
	}

	private static Map<String, Point> positions(Object... nameXY) {
		Map<String, Point> result = new LinkedHashMap<String, Point>();
		for (int i = 0; i < nameXY.length; i += 3) {
			result.put((String) nameXY[i], new Point((Integer) nameXY[i + 1], (Integer) nameXY[i + 2]));
		}
		return result;
	}

	private static void assertPoint(Point point, int x, int y) {
		assertEquals(x, point.getX());
		assertEquals(y, point.getY());
	}
}
