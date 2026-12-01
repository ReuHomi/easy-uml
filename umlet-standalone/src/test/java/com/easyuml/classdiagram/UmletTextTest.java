package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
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
		int lines;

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
		public void drawLines(PointDouble... points) {
			lines++;
		}

		@Override
		public void drawRectangle(double x, double y, double width, double height) {}

		@Override
		public void drawRectangleRound(double x, double y, double width, double height, double radius) {}

		@Override
		public void printHelper(StringStyle[] lines, PointDouble point, AlignHorizontal align) {
			printed.addAll(Arrays.asList(lines));
		}

		/** 그린 글이 text와 정확히 같은 줄(trim 없이 비교). 보호 표시가 남아 있으면 찾지 못한다. */
		StringStyle find(String text) {
			for (StringStyle s : printed) {
				if (s.getStringWithoutMarkup().equals(text)) {
					return s;
				}
			}
			throw new AssertionError("not printed exactly: [" + text + "] in " + printed);
		}

		void assertNoGuardDrawn() {
			for (StringStyle s : printed) {
				assertFalse("guard drawn: " + s, s.getStringWithoutMarkup().contains(StringStyle.TEXT_GUARD));
			}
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

	private static String relationPanel(String label) {
		com.easyuml.parser.model.Relation r = new com.easyuml.parser.model.Relation(0, "A", "B", "none", "dependency", "solid", label, null, null, null);
		return RelationTextBuilder.panelText(r);
	}

	private static RecordingComponent drawClass(RecordingClass element, String panel) {
		return draw(element, panel, "", new Rectangle(0, 0, 200, 200));
	}

	private static RecordingComponent drawRelation(RecordingRelation element, String panel) {
		return draw(element, panel, "10;10;150;10", new Rectangle(0, 0, 160, 40));
	}

	// 이슈 #138 테스트 1
	@Test
	public void settingLikeMemberIsShownAsText() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("A", "bg=#ff0000"));
		assertNull(element.error);
		c.drawer.find("bg=#ff0000");
		Theme theme = ThemeFactory.getCurrentTheme();
		assertEquals(theme.getColor(Theme.ColorStyle.DEFAULT_BACKGROUND), c.drawer.getBackgroundColor());
	}

	// 이슈 #138 테스트 2
	@Test
	public void settingLikeRelationLabelIsShownAsText() {
		String panel = relationPanel("lt=..");
		assertTrue(panel, panel.startsWith("lt=->\n"));
		RecordingRelation element = new RecordingRelation();
		RecordingComponent c = drawRelation(element, panel);
		assertNull(element.error);
		c.drawer.find("lt=..");
	}

	// 이슈 #138 테스트 3
	@Test
	public void classLabelKeepsItsStars() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("*A*"));
		assertNull(element.error);
		StringStyle name = c.drawer.find("*A*");
		assertEquals(Collections.singleton(FormatLabels.BOLD), name.getFormat());
	}

	// 이슈 #138 테스트 4: 보호 표시는 그려지지도 폭에 들어가지도 않는다
	@Test
	public void guardIsNotDrawnNorMeasured() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("*A*", "bg=#ff0000", "-", "/x/$"));
		c.drawer.assertNoGuardDrawn();
		String guarded = PanelText.memberLine("bg=#ff0000");
		assertTrue(guarded.contains(StringStyle.TEXT_GUARD));
		assertEquals(c.drawer.textWidth("bg=#ff0000"), c.drawer.textWidth(guarded), 0.0);
	}

	@Test
	public void separatorLikeMembersAreShownAsText() {
		RecordingClass plain = new RecordingClass();
		int linesWithPlainMembers = drawClass(plain, classPanel("A", "x", "y", "z")).drawer.lines;
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("A", "-", "-.", "-.."));
		assertNull(element.error);
		c.drawer.find("-");
		c.drawer.find("-.");
		c.drawer.find("-..");
		assertEquals(linesWithPlainMembers, c.drawer.lines);
	}

	@Test
	public void innerClassLikeMembersAreShownAsText() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("A", "innerclass}", "{innerclass"));
		assertNull(element.error);
		c.drawer.find("innerclass}");
		c.drawer.find("{innerclass");
	}

	@Test
	public void abstractItalicMemberIsNotAComment() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("A", "/기울임/*"));
		assertNull(element.error);
		StringStyle member = c.drawer.find("/기울임/");
		assertEquals(Collections.singleton(FormatLabels.ITALIC), member.getFormat());
	}

	@Test
	public void staticMemberWithFormatLikeTextKeepsInnerMarkers() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("A", "_x_$"));
		StringStyle member = c.drawer.find("_x_");
		assertEquals(Collections.singleton(FormatLabels.UNDERLINE), member.getFormat());
	}

	@Test
	public void settingInMultiLineClassLabelIsShownAsText() {
		RecordingClass element = new RecordingClass();
		RecordingComponent c = drawClass(element, classPanel("Name\nfg=red"));
		assertNull(element.error);
		assertEquals(Collections.singleton(FormatLabels.BOLD), c.drawer.find("Name").getFormat());
		assertEquals(Collections.singleton(FormatLabels.BOLD), c.drawer.find("fg=red").getFormat());
		Theme theme = ThemeFactory.getCurrentTheme();
		assertEquals(theme.getColor(Theme.ColorStyle.DEFAULT_FOREGROUND), c.drawer.getForegroundColor());
	}

	@Test
	public void arrowLikeRelationLabelEndsAreShownAsText() {
		for (String label : new String[] { "이동 >", "이동 ^", "이동 v", "< 뒤로" }) {
			RecordingRelation element = new RecordingRelation();
			RecordingComponent c = drawRelation(element, relationPanel(label));
			assertNull(label, element.error);
			c.drawer.find(label);
			c.drawer.assertNoGuardDrawn();
		}
	}

	@Test
	public void settingInMultiLineRelationLabelIsShownAsText() {
		RecordingRelation element = new RecordingRelation();
		RecordingComponent c = drawRelation(element, relationPanel("uses\nfg=red"));
		assertNull(element.error);
		c.drawer.find("uses");
		c.drawer.find("fg=red");
		Theme theme = ThemeFactory.getCurrentTheme();
		assertEquals(theme.getColor(Theme.ColorStyle.DEFAULT_FOREGROUND), c.drawer.getForegroundColor());
	}

	// 문법이 만든 진짜 설정 줄(구분선, lt=, 색)은 그대로 동작한다
	@Test
	public void grammarSettingsStillWork() {
		RecordingClass withColor = new RecordingClass();
		ClassNode node = new ClassNode("A", "A", null, Collections.<String> emptyList(), null, true, null, Collections.<Member> emptyList());
		RecordingComponent c = drawClass(withColor, ClassTextBuilder.panelText(node, Collections.singletonList("bg=#00ff00")));
		assertNull(withColor.error);
		Theme theme = ThemeFactory.getCurrentTheme();
		assertNotEquals(theme.getColor(Theme.ColorStyle.DEFAULT_BACKGROUND), c.drawer.getBackgroundColor());

		RecordingClass noMembers = new RecordingClass();
		int linesWithoutSeparators = drawClass(noMembers, classPanel("A")).drawer.lines;
		RecordingClass withMembers = new RecordingClass();
		int linesWithSeparators = drawClass(withMembers, classPanel("A", "x")).drawer.lines;
		assertTrue(linesWithSeparators > linesWithoutSeparators);

		RecordingRelation dashed = new RecordingRelation();
		com.easyuml.parser.model.Relation r = new com.easyuml.parser.model.Relation(0, "A", "B", "none", "dependency", "dotted", "uses", null, null, null);
		String panel = RelationTextBuilder.panelText(r);
		assertTrue(panel, panel.startsWith("lt=.>\n"));
		drawRelation(dashed, panel).drawer.find("uses");
		assertNull(dashed.error);
	}

	@Test
	public void plainTextIsUnchanged() {
		assertEquals("*Animal*", PanelText.nameLine("Animal", null));
		assertEquals("+String name", PanelText.memberLine("+String name"));
		assertEquals("uses", PanelText.labelLine("uses"));
		assertEquals("_+int count_", PanelText.memberLine("+int count$"));
		assertEquals("/+draw() void/", PanelText.memberLine("+draw() void*"));
		assertEquals("a -> b", PanelText.labelLine("a -> b"));
	}

	@Test
	public void guardIsPlacedInsideTheFormatWrap() {
		String g = StringStyle.TEXT_GUARD;
		assertEquals(g + "bg=#ff0000", PanelText.memberLine("bg=#ff0000"));
		assertEquals(g + "//x", PanelText.memberLine("//x"));
		assertEquals(g + "--", PanelText.memberLine("--"));
		assertEquals(g + "_x_", PanelText.memberLine("_x_"));
		assertEquals("/" + g + "/x//", PanelText.memberLine("/x/*"));
		assertEquals("_" + g + "/x/_", PanelText.memberLine("/x/$"));
		assertEquals("*" + g + "*A**", PanelText.nameLine("*A*", null));
		assertEquals("*A*\n*fg=red*", PanelText.nameLine("A\nfg=red", null)); // 줄마다 굵게 감싸면 설정으로 읽히지 않음
		assertEquals("*A*\n\n*B*", PanelText.nameLine("A\n\nB", null));
		assertEquals(g + "lt=..", PanelText.labelLine("lt=.."));
		assertEquals("go >" + g, PanelText.labelLine("go >"));
		assertEquals(g + "< back", PanelText.labelLine("< back"));
	}
}
