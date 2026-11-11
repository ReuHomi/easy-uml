package com.easyuml.sequence;

import com.baselet.control.StringStyle;
import com.baselet.control.basics.geom.DimensionDouble;
import com.baselet.control.basics.geom.PointDouble;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.AlignHorizontal;
import com.baselet.diagram.draw.DrawHandler;
import com.baselet.element.interfaces.Component;

/** 화면에 그리지 않는 UMLet 컴포넌트. 요소의 위치·붙음 계산만 테스트할 때 쓴다. */
final class HeadlessComponent implements Component {

	private Rectangle bounds = new Rectangle();
	private final DrawHandler drawer = new NullDrawHandler();
	private final DrawHandler metaDrawer = new NullDrawHandler();

	@Override
	public void setBoundsRect(Rectangle rect) {
		bounds = rect.copy();
	}

	@Override
	public Rectangle getBoundsRect() {
		return bounds.copy();
	}

	@Override
	public void repaintComponent() {}

	@Override
	public DrawHandler getDrawHandler() {
		return drawer;
	}

	@Override
	public DrawHandler getMetaDrawHandler() {
		return metaDrawer;
	}

	@Override
	public void afterModelUpdate() {}

	@Override
	public void translateForExport() {}

	private static final class NullDrawHandler extends DrawHandler {

		@Override
		protected DimensionDouble textDimensionHelper(StringStyle singleLine) {
			return new DimensionDouble(8.0 * singleLine.getStringWithoutMarkup().length(), 14);
		}

		@Override
		protected double getDefaultFontSize() {
			return 14;
		}

		@Override
		public void drawArc(double x, double y, double width, double height, double start, double extent, boolean open) {}

		@Override
		public void drawCircle(double x, double y, double radius) {}

		@Override
		public void drawEllipse(double x, double y, double width, double height) {}

		@Override
		public void drawLines(PointDouble... points) {}

		@Override
		public void drawRectangle(double x, double y, double width, double height) {}

		@Override
		public void drawRectangleRound(double x, double y, double width, double height, double radius) {}

		@Override
		public void printHelper(StringStyle[] lines, PointDouble point, AlignHorizontal align) {}
	}
}
