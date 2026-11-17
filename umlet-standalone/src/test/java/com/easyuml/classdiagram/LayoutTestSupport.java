package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.List;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.PointDouble;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.element.sticking.StickingPolygon;
import com.baselet.element.sticking.polygon.SimpleStickingPolygonGenerator;

/** 배치 테스트 공용 도구. */
final class LayoutTestSupport {

	private LayoutTestSupport() {}

	/** 환경 글꼴에 흔들리지 않는 측정기: 글자당 8px(서식 표시 제외), 줄 높이 16px. */
	static final TextMeasurer FAKE = new TextMeasurer() {
		@Override
		public double width(String line) {
			String text = line.replace("\\", "");
			if (text.length() >= 2 && (text.startsWith("*") && text.endsWith("*") || text.startsWith("_") && text.endsWith("_")
					|| text.startsWith("/") && text.endsWith("/"))) {
				text = text.substring(1, text.length() - 1);
			}
			return 8 * text.length();
		}

		@Override
		public double lineHeight() {
			return 16;
		}
	};

	/** UMLet이 클래스 상자에 연결선 끝을 붙은 것으로 보는지(Stickables가 쓰는 판정과 같음, grid 10). */
	static boolean umletSticks(Rectangle box, Point absolute) {
		StickingPolygon polygon = SimpleStickingPolygonGenerator.INSTANCE.generateStickingBorder(
				new com.baselet.control.basics.geom.Rectangle(box.getX(), box.getY(), box.getWidth(), box.getHeight()));
		return polygon.isConnected(new PointDouble(absolute.getX(), absolute.getY()), 10) >= 0;
	}

	/** 상자 테두리까지의 거리. 안쪽이면 가장 가까운 변까지. */
	static double distanceToBorder(Rectangle r, Point p) {
		double x1 = r.getX();
		double y1 = r.getY();
		double x2 = r.getX() + r.getWidth();
		double y2 = r.getY() + r.getHeight();
		double px = p.getX();
		double py = p.getY();
		boolean inside = px >= x1 && px <= x2 && py >= y1 && py <= y2;
		if (inside) {
			return Math.min(Math.min(px - x1, x2 - px), Math.min(py - y1, y2 - py));
		}
		double dx = Math.max(Math.max(x1 - px, 0), px - x2);
		double dy = Math.max(Math.max(y1 - py, 0), py - y2);
		return Math.hypot(dx, dy);
	}

	static List<Point> absolutePoints(ElementSpec relation) {
		String[] parts = relation.getAdditionalAttributes().split(";");
		List<Point> points = new ArrayList<Point>();
		for (int i = 0; i < parts.length; i += 2) {
			points.add(new Point(relation.getBounds().getX() + Integer.parseInt(parts[i]), relation.getBounds().getY() + Integer.parseInt(parts[i + 1])));
		}
		return points;
	}

	static boolean overlaps(Rectangle a, Rectangle b) {
		return a.getX() < b.getX() + b.getWidth() && b.getX() < a.getX() + a.getWidth()
				&& a.getY() < b.getY() + b.getHeight() && b.getY() < a.getY() + a.getHeight();
	}
}
