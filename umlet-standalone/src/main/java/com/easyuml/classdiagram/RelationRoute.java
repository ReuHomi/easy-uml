package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;

/**
 * 손으로 바꾼 연결선 경로. 끝점은 상자의 변과 그 변 시작점에서의 거리, 꺾임점은 절대 좌표로 둔다.
 * 상자를 옮기면 끝점은 상자를 따라가고 꺾임점은 그 자리에 남는다(UMLet이 붙은 끝점만 옮기는 것과 같다).
 * 형식: docs/contracts/layout-comment.md 8절. 캔버스 접근 없음.
 */
public final class RelationRoute {

	/** 끝점이 붙은 상자의 변. */
	public enum Side {
		TOP, BOTTOM, LEFT, RIGHT
	}

	/** 끝점: 변과 거리. 위·아래 변은 왼쪽 끝에서 오른쪽으로, 왼쪽·오른쪽 변은 위쪽 끝에서 아래로 잰 px(확대 100%). */
	public static final class Anchor {
		private final Side side;
		private final int offset;

		/** Requires: side != null && offset >= 0 */
		public Anchor(Side side, int offset) {
			if (side == null || offset < 0) {
				throw new IllegalArgumentException("변과 0 이상의 거리가 필요하다: " + side + " " + offset);
			}
			this.side = side;
			this.offset = offset;
		}

		public Side getSide() {
			return side;
		}

		public int getOffset() {
			return offset;
		}

		@Override
		public boolean equals(Object obj) {
			return obj instanceof Anchor && ((Anchor) obj).side == side && ((Anchor) obj).offset == offset;
		}

		@Override
		public int hashCode() {
			return side.hashCode() * 31 + offset;
		}

		@Override
		public String toString() {
			return side.name().toLowerCase(java.util.Locale.ROOT) + ":" + offset;
		}
	}

	private final Anchor from;
	private final List<Point> bends;
	private final Anchor to;

	/**
	 * Requires: from != null && to != null && bends != null
	 *           && bends의 점은 확대 100%(grid 10) 기준 절대 px, 선의 from 쪽부터 순서대로
	 */
	public RelationRoute(Anchor from, List<Point> bends, Anchor to) {
		this.from = Objects.requireNonNull(from, "from");
		this.to = Objects.requireNonNull(to, "to");
		this.bends = Collections.unmodifiableList(new ArrayList<Point>(Objects.requireNonNull(bends, "bends")));
	}

	public Anchor getFrom() {
		return from;
	}

	public List<Point> getBends() {
		return bends;
	}

	public Anchor getTo() {
		return to;
	}

	/**
	 * Purpose:  캔버스의 선 점 목록을 경로로 바꾼다. 끝점이 상자에서 떨어져 있어도 가장 가까운 변에 붙인다.
	 * Requires: fromBox, toBox != null && points.size() >= 2
	 *           && 모든 좌표는 확대 100% 기준 절대 px. points[0]은 from 쪽 끝점, 마지막은 to 쪽 끝점
	 * Ensures:  result.from == anchorOf(fromBox, points[0]) && result.to == anchorOf(toBox, points[last])
	 *           && result.bends == points[1..last-1]
	 * Effects:  없음
	 */
	public static RelationRoute of(Rectangle fromBox, List<Point> points, Rectangle toBox) {
		if (points.size() < 2) {
			throw new IllegalArgumentException("선에는 점이 두 개 이상 있어야 한다: " + points);
		}
		return new RelationRoute(anchorOf(fromBox, points.get(0)), points.subList(1, points.size() - 1), anchorOf(toBox, points.get(points.size() - 1)));
	}

	/**
	 * Requires: fromBox, toBox != null (확대 100% 기준 절대 px)
	 * Ensures:  result == [pointOf(fromBox, from)] ++ bends ++ [pointOf(toBox, to)] (절대 px)
	 * Effects:  없음
	 */
	public List<Point> points(Rectangle fromBox, Rectangle toBox) {
		List<Point> result = new ArrayList<Point>();
		result.add(pointOf(fromBox, from));
		result.addAll(bends);
		result.add(pointOf(toBox, to));
		return result;
	}

	/**
	 * Purpose:  점에서 가장 가까운 상자 변과 그 변 위의 거리. 상자에서 떨어진 점은 가장 가까운 변으로 붙인다.
	 * Requires: box != null && p != null (확대 100% 기준 절대 px)
	 * Ensures:  side == 점과 변(선분) 사이 거리가 가장 작은 변. 같으면 TOP, BOTTOM, LEFT, RIGHT 순으로 앞의 것
	 *           && TOP·BOTTOM이면 offset == clamp(p.x - box.x, 0, box.width),
	 *              LEFT·RIGHT이면 offset == clamp(p.y - box.y, 0, box.height)
	 * Effects:  없음
	 */
	public static Anchor anchorOf(Rectangle box, Point p) {
		int x = box.getX();
		int y = box.getY();
		int w = box.getWidth();
		int h = box.getHeight();
		int alongX = clamp(p.getX() - x, 0, w);
		int alongY = clamp(p.getY() - y, 0, h);
		double top = Math.hypot(p.getX() - (x + alongX), p.getY() - y);
		double bottom = Math.hypot(p.getX() - (x + alongX), p.getY() - (y + h));
		double left = Math.hypot(p.getX() - x, p.getY() - (y + alongY));
		double right = Math.hypot(p.getX() - (x + w), p.getY() - (y + alongY));
		double best = Math.min(Math.min(top, bottom), Math.min(left, right));
		if (top == best) {
			return new Anchor(Side.TOP, alongX);
		}
		if (bottom == best) {
			return new Anchor(Side.BOTTOM, alongX);
		}
		if (left == best) {
			return new Anchor(Side.LEFT, alongY);
		}
		return new Anchor(Side.RIGHT, alongY);
	}

	/**
	 * Purpose:  변과 거리에서 끝점을 구한다. 상자가 작아져 거리가 변 길이를 넘으면 변의 끝으로 자른다.
	 * Requires: box != null && anchor != null (확대 100% 기준 절대 px)
	 * Ensures:  d == min(anchor.offset, 변 길이)일 때
	 *           TOP == (x + d, y), BOTTOM == (x + d, y + h), LEFT == (x, y + d), RIGHT == (x + w, y + d)
	 * Effects:  없음
	 */
	public static Point pointOf(Rectangle box, Anchor anchor) {
		int x = box.getX();
		int y = box.getY();
		int w = box.getWidth();
		int h = box.getHeight();
		switch (anchor.getSide()) {
			case TOP:
				return new Point(x + Math.min(anchor.getOffset(), w), y);
			case BOTTOM:
				return new Point(x + Math.min(anchor.getOffset(), w), y + h);
			case LEFT:
				return new Point(x, y + Math.min(anchor.getOffset(), h));
			default:
				return new Point(x + w, y + Math.min(anchor.getOffset(), h));
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	@Override
	public boolean equals(Object obj) {
		if (!(obj instanceof RelationRoute)) {
			return false;
		}
		RelationRoute o = (RelationRoute) obj;
		if (!from.equals(o.from) || !to.equals(o.to) || bends.size() != o.bends.size()) {
			return false;
		}
		for (int i = 0; i < bends.size(); i++) {
			if (bends.get(i).getX() != o.bends.get(i).getX() || bends.get(i).getY() != o.bends.get(i).getY()) {
				return false;
			}
		}
		return true;
	}

	/** Ensures: 꺾임점이 같은 순서로 같은가(끝점은 보지 않음) */
	public boolean sameBends(RelationRoute other) {
		return new RelationRoute(from, bends, from).equals(new RelationRoute(from, other.bends, from));
	}

	@Override
	public int hashCode() {
		int hash = from.hashCode() * 31 + to.hashCode();
		for (Point p : bends) {
			hash = hash * 31 + p.getX() * 7 + p.getY();
		}
		return hash;
	}

	@Override
	public String toString() {
		StringBuilder sb = new StringBuilder(from.toString());
		for (Point p : bends) {
			sb.append(' ').append(p.getX()).append(',').append(p.getY());
		}
		return sb.append(' ').append(to).toString();
	}
}
