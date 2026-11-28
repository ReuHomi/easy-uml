package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.List;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;

/**
 * 상자 위치 → 연결선 점 목록과 bounds. 캔버스 접근 없음.
 * 모든 좌표는 확대 100% 기준 px. 상자는 UMLet 붙음 판정과 같게 (x, y)–(x+w, y+h) 사각형으로 본다.
 * 설계: docs/class/design.md 10절
 */
public final class RelationRouter {

	static final int PARALLEL_GAP = 20;
	static final int LOLLIPOP_DISTANCE = 40;
	static final int LOLLIPOP_FIRST = 20;
	static final int LOLLIPOP_STEP = 30;
	static final int SELF_LOOP = 30;
	static final int SELF_STEP = 20;
	static final int MARGIN = 10;

	private RelationRouter() {}

	/**
	 * Purpose:  두 상자 사이 직선의 끝점. 같은 두 상자 사이 k번째(0부터) 선을 n개 중에서
	 *           선과 수직으로 (k - (n-1)/2)·20px 벌린다. 벌린 중심이 상자 밖으로 나가지 않게 줄인다.
	 *           reversed는 이 선이 묶음 기준과 반대 방향(b → a 기준)일 때 true. 방향이 달라도 같은 쪽으로 벌어지게 한다.
	 *           두 상자의 중심이 같으면(같은 @layout) 묶음 기준 +x 방향을 쓴다(reversed면 −x). 그래서 같은 위치의
	 *           A → B와 B → A도 서로 벌어진다. 중심이 다르면 계산은 이 대체 방향이 생기기 전과 같다.
	 * Requires: a, b는 상자(절대 좌표) && 0 <= k < n. 중심이 다르면 서로 겹치지 않음
	 * Ensures:  result == [from 끝점, to 끝점] (절대 좌표, 정수)
	 *           && 각 끝점과 자기 상자 테두리의 거리 < 1
	 *           && n == 1이고 중심이 다르면 두 끝점은 두 상자 중심을 잇는 선 위
	 *           && 중심이 같고 n == 1, !reversed이면 from == a의 오른쪽 변 가운데, to == b의 왼쪽 변 가운데
	 * Effects:  없음
	 */
	public static List<Point> straight(Rectangle a, Rectangle b, int k, int n, boolean reversed) {
		double ax = a.getX() + a.getWidth() / 2.0;
		double ay = a.getY() + a.getHeight() / 2.0;
		double bx = b.getX() + b.getWidth() / 2.0;
		double by = b.getY() + b.getHeight() / 2.0;
		double dx = bx - ax;
		double dy = by - ay;
		double len = Math.hypot(dx, dy);
		boolean coincident = len == 0;
		if (coincident) {
			dx = reversed ? -1 : 1;
			dy = 0;
			len = 1;
		}
		if (n > 1) {
			double nx = -dy / len;
			double ny = dx / len;
			double limit = Math.min(halfExtent(a, nx, ny), halfExtent(b, nx, ny)) - 2;
			double offset = (k - (n - 1) / 2.0) * PARALLEL_GAP * (reversed ? -1 : 1);
			offset = Math.max(-limit, Math.min(limit, offset));
			ax += nx * offset;
			ay += ny * offset;
			bx += nx * offset;
			by += ny * offset;
		}
		List<Point> points = new ArrayList<Point>();
		if (coincident) {
			points.add(exit(a, ax, ay, dx, dy));
			points.add(exit(b, bx, by, -dx, -dy));
		} else {
			points.add(exit(a, ax, ay, bx - ax, by - ay));
			points.add(exit(b, bx, by, ax - bx, ay - by));
		}
		return points;
	}

	private static double halfExtent(Rectangle r, double nx, double ny) {
		return Math.abs(nx) * r.getWidth() / 2.0 + Math.abs(ny) * r.getHeight() / 2.0;
	}

	/** (px, py)는 r 안. 그 점에서 (dx, dy) 방향으로 나가며 r 테두리와 만나는 점. */
	private static Point exit(Rectangle r, double px, double py, double dx, double dy) {
		double t = Double.POSITIVE_INFINITY;
		if (dx > 0) {
			t = Math.min(t, (r.getX() + r.getWidth() - px) / dx);
		}
		else if (dx < 0) {
			t = Math.min(t, (r.getX() - px) / dx);
		}
		if (dy > 0) {
			t = Math.min(t, (r.getY() + r.getHeight() - py) / dy);
		}
		else if (dy < 0) {
			t = Math.min(t, (r.getY() - py) / dy);
		}
		if (Double.isInfinite(t)) {
			t = 0;
		}
		return new Point((int) Math.round(px + t * dx), (int) Math.round(py + t * dy));
	}

	/**
	 * Purpose:  자기 자신 관계. 오른쪽 위 모서리를 감싸는 사각 고리. k번째 고리는 20px씩 크다.
	 * Requires: r은 상자(절대 좌표) && k >= 0
	 * Ensures:  result는 점 5개(절대 좌표). 첫 점은 위 변 (x+w-20, y), 마지막 점은 오른쪽 변 (x+w, y+20)
	 *           && 가운데 점은 모두 상자 밖
	 * Effects:  없음
	 */
	public static List<Point> selfLoop(Rectangle r, int k) {
		int right = r.getX() + r.getWidth();
		int top = r.getY();
		int reach = SELF_LOOP + k * SELF_STEP;
		List<Point> points = new ArrayList<Point>();
		points.add(new Point(right - 20, top));
		points.add(new Point(right - 20, top - reach));
		points.add(new Point(right + reach, top - reach));
		points.add(new Point(right + reach, top + 20));
		points.add(new Point(right, top + 20));
		return points;
	}

	/**
	 * Purpose:  lollipop. 상자 오른쪽 변에서 오른쪽 40px 빈 자리까지 수평선. 원은 빈 자리 쪽 끝에 그려진다.
	 * Requires: r은 클래스 상자(절대 좌표) && k >= 0 (그 상자의 lollipop 중 index 순서)
	 * Ensures:  yk == y + 20 + 30·k, 상자 쪽 점 == (x+w, yk), 빈 자리 점 == (x+w+40, yk)
	 *           && circleAtStart이면 result == [빈 자리 점, 상자 쪽 점], 아니면 [상자 쪽 점, 빈 자리 점]
	 * Effects:  없음
	 */
	public static List<Point> lollipop(Rectangle r, int k, boolean circleAtStart) {
		int right = r.getX() + r.getWidth();
		int y = r.getY() + LOLLIPOP_FIRST + k * LOLLIPOP_STEP;
		Point box = new Point(right, y);
		Point free = new Point(right + LOLLIPOP_DISTANCE, y);
		List<Point> points = new ArrayList<Point>();
		points.add(circleAtStart ? free : box);
		points.add(circleAtStart ? box : free);
		return points;
	}

	/**
	 * Purpose:  UMLet Relation의 bounds와 additional_attributes("x1;y1;x2;y2;...")를 만든다.
	 * Requires: points.size() >= 2 (절대 좌표)
	 * Ensures:  result.bounds == 점들의 외곽을 사방 10px 넓혀 10의 배수로 바깥쪽 맞춤
	 *           && result.attributes의 i번째 점 == points[i] - (bounds.x, bounds.y)
	 * Effects:  없음
	 */
	public static Geometry toRelationGeometry(List<Point> points) {
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxY = Integer.MIN_VALUE;
		for (Point p : points) {
			minX = Math.min(minX, p.getX());
			minY = Math.min(minY, p.getY());
			maxX = Math.max(maxX, p.getX());
			maxY = Math.max(maxY, p.getY());
		}
		int bx = floor10(minX - MARGIN);
		int by = floor10(minY - MARGIN);
		int bw = BoxSizer.ceil10(maxX + MARGIN) - bx;
		int bh = BoxSizer.ceil10(maxY + MARGIN) - by;
		StringBuilder sb = new StringBuilder();
		for (Point p : points) {
			if (sb.length() > 0) {
				sb.append(';');
			}
			sb.append(p.getX() - bx).append(';').append(p.getY() - by);
		}
		return new Geometry(new Rectangle(bx, by, bw, bh), sb.toString());
	}

	public static final class Geometry {
		public final Rectangle bounds;
		public final String attributes;

		Geometry(Rectangle bounds, String attributes) {
			this.bounds = bounds;
			this.attributes = attributes;
		}
	}

	private static int floor10(int value) {
		return Math.floorDiv(value, 10) * 10;
	}
}
