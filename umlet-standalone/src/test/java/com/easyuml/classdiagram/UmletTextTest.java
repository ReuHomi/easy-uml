package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.baselet.control.StringStyle;
import com.baselet.control.basics.geom.DimensionDouble;
import com.baselet.control.basics.geom.PointDouble;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.AlignHorizontal;
import com.baselet.control.enums.FormatLabels;
import com.baselet.diagram.draw.DrawHandler;
import com.baselet.diagram.draw.helper.theme.Theme;
import com.baselet.diagram.draw.helper.theme.ThemeFactory;
import com.baselet.element.NewGridElement;
import com.baselet.element.elementnew.uml.Class;
import com.baselet.element.interfaces.Component;
import com.baselet.element.interfaces.DrawHandlerInterface;
import com.baselet.element.relation.Relation;
import com.baselet.element.sticking.StickableMap;
import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.Member;

/**
 * #105 B7: 만든 패널 글을 진짜 UMLet 요소에 넣어, 사용자 글이 설정·서식으로 먹히지 않고 글로 그려지는지 본다.
 */
public class UmletTextTest {

	private static final DrawHandlerInterface HANDLER = new DrawHandlerInterface() {
		@Override
		public void updatePropertyPanel() {}

		@Override
		public int getGridSize() {
			return 10;
		}

		@Override
		public StickableMap getStickableMap() {
			return StickableMap.EMPTY_MAP;
		}

		@Override
		public boolean isInitialized() {
			return true;
		}
	};

	private static final class RecordingClass extends Class {
		String error;

		@Override
		protected void drawError(DrawHandler drawer, String errorText) {
			error = errorText;
		}
	}

	private static final class RecordingRelation extends Relation {
		String error;

		@Override
		protected void drawError(DrawHandler drawer, String errorText) {
			error = errorText;
		}
	}

	/** 그린 글 줄(서식 문자를 뗀 글)과 서식을 모은다. */
	private static final class PrintRecorder extends DrawHandler {
		final List<StringStyle> printed = new ArrayList<StringStyle>();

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
		public void printHelper(StringStyle[] lines, PointDouble point, AlignHorizontal align) {
			printed.addAll(Arrays.asList(lines));
		}

		StringStyle find(String trimmed) {
			for (StringStyle s : printed) {
				if (s.getStringWithoutMarkup().trim().equals(trimmed)) {
					return s;
				}
			}
			throw new AssertionError("not printed: " + trimmed + " in " + printed);
		}
	}

	private static final class RecordingComponent implements Component {
		private Rectangle bounds = new Rectangle();
		final PrintRecorder drawer = new PrintRecorder();
		private final PrintRecorder metaDrawer = new PrintRecorder();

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
	}

	private static RecordingComponent draw(NewGridElement element, String panel, String additional, Rectangle bounds) {
		RecordingComponent component = new RecordingComponent();
		element.init(bounds, panel, additional, component, HANDLER);
		element.updateModelFromText();
		return component;
	}

	private static String classPanel(String label, String... members) {
		List<Member> list = new ArrayList<Member>();
		for (String m : members) {
			list.add(new Member("field", null, m, null));
		}
		ClassNode node = new ClassNode("A", label, null, Collections.<String> emptyList(), null, true, null, list);
		return ClassTextBuilder.panelText(node, Collections.<String> emptyList());
	}

	@Test
	public void settingLikeMemberIsShownAsText() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = draw(element, classPanel("A", "bg=#ff0000"), "", new Rectangle(0, 0, 200, 100));
		assertNull(element.error);
		c.drawer.find("bg=#ff0000");
		Theme theme = ThemeFactory.getCurrentTheme();
		assertEquals(theme.getColor(Theme.ColorStyle.DEFAULT_BACKGROUND), c.drawer.getBackgroundColor());
	}

	@Test
	public void settingLikeRelationLabelIsShownAsText() {
		com.easyuml.parser.model.Relation r = new com.easyuml.parser.model.Relation(0, "A", "B", "none", "dependency", "solid", "lt=..", null, null, null);
		String panel = RelationTextBuilder.panelText(r);
		assertTrue(panel, panel.startsWith("lt=->\n"));
		RecordingRelation element = new RecordingRelation();
		RecordingComponent c = draw(element, panel, "10;10;150;10", new Rectangle(0, 0, 160, 40));
		assertNull(element.error);
		c.drawer.find("lt=..");
	}

	@Test
	public void classLabelKeepsItsStars() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = draw(element, classPanel("*A*"), "", new Rectangle(0, 0, 200, 100));
		assertNull(element.error);
		StringStyle name = c.drawer.find("*A*");
		assertEquals(Collections.singleton(FormatLabels.BOLD), name.getFormat());
	}

	@Test
	public void plainTextIsUnchanged() {
		assertEquals("*Animal*", PanelText.nameLine("Animal", null));
		assertEquals("+String name", PanelText.memberLine("+String name"));
		assertEquals("uses", PanelText.labelLine("uses"));
		assertEquals("_+int count_", PanelText.memberLine("+int count$"));
		assertEquals("/+draw() void/", PanelText.memberLine("+draw() void*"));
	}

	@Test
	public void guardsCoverCommentSeparatorAndFormatMarkers() {
		assertEquals(" bg=#ff0000", PanelText.memberLine("bg=#ff0000"));
		assertEquals(" //x", PanelText.memberLine("//x"));
		assertEquals(" --", PanelText.memberLine("--"));
		assertEquals("_x_ ", PanelText.memberLine("_x_"));
		assertEquals("_/x/ _", PanelText.memberLine("/x/$"));
		assertEquals("**A* *", PanelText.nameLine("*A*", null));
		assertEquals(" lt=..", PanelText.labelLine("lt=.."));
	}
}
