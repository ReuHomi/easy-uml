package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.config.Config;
import com.baselet.control.constants.Constants;
import com.baselet.control.enums.Direction;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.interfaces.GridElement;
import com.baselet.element.sticking.StickableMap;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.CurrentGui;
import com.baselet.gui.command.Command;
import com.baselet.gui.command.Macro;
import com.baselet.gui.command.Move;
import com.easyuml.parser.NodeMermaidParser;

/**
 * #45 2단계 끝에서 끝까지: 진짜 파서와 UMLet 캔버스에서 연결선을 꺾거나 끝점을 옮기면 그 즉시 `%% @route`에 적히고,
 * 다시 그려도·저장 → 새 창에서 열기를 해도 같은 선이 된다. 상자만 옮겨 붙은 끝점이 따라간 것은 적지 않는다.
 * Node나 빌드한 브리지가 없으면 NodeMermaidParserTest처럼 건너뛴다.
 */
public class RelationRoutesToCodeTest {

	private static final long WAIT_SECONDS = 20;
	private static final String CODE = "classDiagram\nclass Animal {\n  +String name\n}\nclass Dog\nAnimal <|-- Dog\n";
	private static final String ID = "Animal Dog extension none solid 0";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private String previousUiManager;
	private final List<CodeEditorPanel> editors = new ArrayList<CodeEditorPanel>();

	private static final class CanvasTabs implements MermaidFileController.Tabs {
		final JTabbedPane pane = new JTabbedPane();

		JScrollPane add() {
			JScrollPane tab = DiagramHandler.forExport(null).getDrawPanel().getScrollPane();
			pane.addTab("diagram", tab);
			pane.setSelectedComponent(tab);
			return tab;
		}

		@Override
		public Component selected() {
			return pane.getSelectedComponent();
		}

		@Override
		public List<Component> all() {
			List<Component> result = new ArrayList<Component>();
			for (int i = 0; i < pane.getTabCount(); i++) {
				result.add(pane.getComponentAt(i));
			}
			return result;
		}

		@Override
		public Component createTab() {
			return add();
		}

		@Override
		public void select(Component tab) {
			pane.setSelectedComponent(tab);
		}

		@Override
		public boolean canvasIsEmpty(Component tab) {
			return UmletTabs.handlerOf(tab).getDrawPanel().getGridElements().isEmpty();
		}

		@Override
		public void showModified(Component tab, boolean modified) {
			UmletTabs.handlerOf(tab).setChanged(modified);
		}

		@Override
		public void exportImage(Component tab, String format, File file) throws IOException {
			ImageExport.write(UmletTabs.handlerOf(tab), format, file);
		}
	}

	private static final class Dialogs implements MermaidFileController.Dialogs {
		File next;
		int canvasQuestions;

		@Override
		public File chooseFileToSave(File suggested) {
			return next;
		}

		@Override
		public File chooseImageFile(File suggested) {
			return next;
		}

		@Override
		public boolean confirmOverwrite(File file) {
			return true;
		}

		@Override
		public MermaidFileController.SaveChoice askSaveChanges(String name) {
			return MermaidFileController.SaveChoice.CANCEL;
		}

		@Override
		public boolean confirmDiscardCanvasEdits(String name) {
			canvasQuestions++;
			return false;
		}

		@Override
		public void showError(String message) {
			throw new AssertionError(message);
		}

		@Override
		public void showInfo(String message) {}
	}

	private final class Window {
		final CanvasTabs tabs = new CanvasTabs();
		final JScrollPane tab = tabs.add();
		final CodeEditorPanel editor = new CodeEditorPanel(NodeMermaidParser.fromRepository(), 10);
		final Dialogs dialogs = new Dialogs();
		final MermaidFileController controller;

		Window() {
			editors.add(editor);
			editor.connectTabs(tabs.pane);
			controller = new MermaidFileController(editor, tabs, dialogs);
		}

		DiagramHandler handler() {
			return UmletTabs.handlerOf(tab);
		}

		GridElement element(int index) {
			return handler().getDrawPanel().getGridElements().get(index);
		}

		String code() {
			return editor.getCodeText();
		}
	}

	@BeforeClass
	public static void requireNodeBridge() {
		Assume.assumeTrue("Node가 없어 건너뛴다", nodeWorks());
		Path bridgeDir = findBridgeDirectory();
		Assume.assumeTrue("mermaid-bridge 폴더를 찾지 못해 건너뛴다", bridgeDir != null);
		Assume.assumeTrue("npm ci를 하지 않아 건너뛴다", Files.isDirectory(bridgeDir.resolve("node_modules")));
		Assume.assumeTrue("npm run build:grammar를 하지 않아 건너뛴다", Files.isRegularFile(bridgeDir.resolve("dist").resolve("classParser.cjs")));
	}

	@Before
	public void initializeUmlet() {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
		previousUiManager = Config.getInstance().getUiManager();
		if (previousUiManager == null) {
			Config.getInstance().setUiManager(UIManager.getSystemLookAndFeelClassName());
		}
	}

	@After
	public void closeEditors() throws Exception {
		onEdt(() -> {
			for (CodeEditorPanel editor : editors) {
				editor.close();
			}
			return null;
		});
		Config.getInstance().setUiManager(previousUiManager);
	}

	/** 꺾임점을 만들면 @route에 적히고, 다른 상자를 옮겨도 꺾임점은 남고 끝점은 따라가며, 저장 → 다시 열기 하면 같다. */
	@Test
	public void aBendGoesIntoTheCodeSurvivesMovesAndReopensTheSame() throws Exception {
		final Window window = open(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		final Point bend = onEdt(() -> {
			GridElement line = relation(window);
			List<Point> points = absolutePoints(window, line);
			Point mid = new Point(round10((points.get(0).getX() + points.get(1).getX()) / 2 + 120), round10((points.get(0).getY() + points.get(1).getY()) / 2));
			setAbsolutePoints(window, line, Arrays.asList(points.get(0), mid, points.get(1)));
			release(line);
			return mid;
		});
		String code = awaitCode(window, c -> c.contains("%% @route " + ID + " "));
		assertTrue(code, code.contains(" " + bend.getX() + "," + bend.getY() + " "));
		shown = awaitCanvas(window.tab, shown);
		assertEquals("다시 그려도 꺾임점이 있다", bend.toString(), onEdt(() -> absolutePoints(window, relation(window)).get(1)).toString());
		assertFalse(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));

		final String routeLine = routeLine(code);
		onEdt(() -> {
			window.editor.onBoxesMoved(window.tab, Collections.singletonMap("Dog", new Point(420, 340)));
			return null;
		});
		awaitCode(window, c -> c.contains("%% @layout Dog 420 340"));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			List<Point> points = absolutePoints(window, relation(window));
			assertEquals("상자를 옮겨도 꺾임점은 그대로", bend.toString(), points.get(1).toString());
			Rectangle dog = boxBounds(window, 1);
			assertTrue("끝점은 Dog를 따라간다: " + points + " " + dog, onBorder(dog, points.get(points.size() - 1)));
			assertEquals("상자 이동으로 경로 줄은 바뀌지 않는다", routeLine, routeLine(window.code()));
			return null;
		});
		assertReopensTheSame(window, shown, "bend.mmd");
	}

	/** 끝점만 옮긴 곧은 선(점 두 개)도 @route에 남는다. */
	@Test
	public void anEndpointMovedAlongTheBoxIsKeptWithoutBends() throws Exception {
		final Window window = open(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			GridElement line = relation(window);
			List<Point> points = absolutePoints(window, line);
			Rectangle animal = boxBounds(window, 0);
			Point start = new Point(animal.getX() + 10, animal.getY() + animal.getHeight());
			setAbsolutePoints(window, line, Arrays.asList(start, points.get(1)));
			release(line);
			return null;
		});
		String code = awaitCode(window, c -> c.contains("%% @route " + ID + " bottom:10 "));
		assertEquals("꺾임점 없음", 2 + 6, routeLine(code).trim().split("\\s+").length - 2);
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			Rectangle animal = boxBounds(window, 0);
			assertEquals(new Point(animal.getX() + 10, animal.getY() + animal.getHeight()).toString(), absolutePoints(window, relation(window)).get(0).toString());
			return null;
		});
		assertReopensTheSame(window, shown, "endpoint.mmd");
	}

	/** 상자만 옮겨 UMLet이 붙은 끝점을 따라 옮긴 것은 선 편집이 아니다. */
	@Test
	public void movingABoxDoesNotWriteARoute() throws Exception {
		final Window window = open(CODE);
		awaitCanvas(window.tab, null);
		onEdt(() -> {
			GridElement dog = window.element(1);
			GridElement line = relation(window);
			List<Point> points = absolutePoints(window, line);
			Rectangle r = dog.getRectangle();
			dog.setLocation(r.x + 100, r.y + 50);
			Point end = points.get(points.size() - 1);
			setAbsolutePoints(window, line, Arrays.asList(points.get(0), new Point(end.getX() + 100, end.getY() + 50)));
			release(dog);
			return null;
		});
		String code = awaitCode(window, c -> c.contains("%% @layout Dog "));
		Thread.sleep(500);
		assertFalse("붙은 끝점이 따라간 것은 @route가 아니다: " + code, onEdt(() -> window.code()).contains("@route"));
	}

	/** 경로가 있는 선의 상자 크기를 바꿔도 꺾임점은 그대로다. */
	@Test
	public void resizingABoxKeepsTheBends() throws Exception {
		final Point bend = new Point(400, 60);
		final Window window = open(CODE + "%% @layout Animal 20 20\n%% @layout Dog 320 260\n%% @route " + ID + " right:20 400,60 top:40\n");
		List<String> shown = awaitCanvas(window.tab, null);
		assertEquals(bend.toString(), onEdt(() -> absolutePoints(window, relation(window)).get(1)).toString());
		onEdt(() -> {
			GridElement animal = window.element(0);
			Rectangle r = animal.getRectangle();
			animal.setRectangle(new Rectangle(r.x, r.y, r.width + 60, r.height + 40));
			GridElement line = relation(window);
			List<Point> points = absolutePoints(window, line);
			Point start = points.get(0);
			setAbsolutePoints(window, line, Arrays.asList(new Point(start.getX() + 60, start.getY()), points.get(1), points.get(2)));
			release(animal);
			return null;
		});
		awaitCode(window, c -> c.contains("%% @size Animal "));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			List<Point> points = absolutePoints(window, relation(window));
			assertEquals("꺾임점은 그대로", bend.toString(), points.get(1).toString());
			assertTrue("끝점은 커진 상자의 오른쪽 변: " + points, onBorder(boxBounds(window, 0), points.get(0)));
			assertTrue(window.code(), window.code().contains("%% @route " + ID + " right:20 400,60 top:40"));
			return null;
		});
	}

	/** "선 자동 경로로" 메뉴는 @route 줄을 지우고 곧은 자동 경로로 다시 그린다. */
	/**
	 * #109 B6: 격자에 맞지 않는 @layout 좌표는 UMLet이 격자에 맞춰 그리지만, 연결선은 그려진 상자에 붙고,
	 * 옮기지 않은 상자의 좌표는 저장해도 사람이 쓴 그대로 남으며, 다시 열면 같은 그림이다.
	 */
	@Test
	public void anOffGridLayoutIsKeptOnSaveAndLinesStayOnTheBoxes() throws Exception {
		final String code = "classDiagram\n%% @layout Animal 123 87\n%% @layout Dog 301 263\nclass Animal\nclass Dog\nAnimal --> Dog\n";
		final Window window = open(code);
		final List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			assertEquals("Rectangle [x=120, y=80, width=80, height=30]", boxBounds(window, 0).toString());
			List<Point> points = absolutePoints(window, relation(window));
			assertTrue("시작점이 Animal 테두리에 있다: " + points, onBorder(boxBounds(window, 0), points.get(0)));
			assertTrue("끝점이 Dog 테두리에 있다: " + points, onBorder(boxBounds(window, 1), points.get(points.size() - 1)));
			assertFalse(window.editor.hasCanvasOnlyEdits(window.tab));
			return null;
		});
		final File file = new File(folder.getRoot(), "offgrid.mmd");
		onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertEquals("옮기지 않은 상자의 좌표는 그대로다", code, window.code());
			return null;
		});
		assertEquals(code, MermaidFiles.read(file.toPath()));
		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		assertEquals("다시 연 그림 == 저장한 그림", shown, awaitCanvas(second.tab, null));

		onEdt(() -> {
			GridElement animal = window.element(0);
			animal.setLocation(animal.getRectangle().x + 20, animal.getRectangle().y + 30);
			release(animal);
			return null;
		});
		String moved = awaitCode(window, c -> !c.equals(code));
		assertEquals("옮긴 상자는 그려진 위치를 적는다", code.replace("%% @layout Animal 123 87", "%% @layout Animal 140 110"), moved);
	}

	@Test
	public void theResetMenuGoesBackToTheAutomaticRoute() throws Exception {
		final Window window = open(CODE + "%% @route " + ID + " right:20 400,60 top:40\n");
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			JMenuItem none = RouteMenu.create(window.handler(), Collections.singletonList(window.element(0)));
			assertFalse("상자만 고르면 꺼진다", none.isEnabled());
			JMenuItem item = RouteMenu.create(window.handler(), Collections.singletonList(relation(window)));
			assertTrue(item.isEnabled());
			item.doClick();
			return null;
		});
		awaitCode(window, c -> !c.contains("@route"));
		awaitCanvas(window.tab, shown);
		assertEquals(2, (int) onEdt(() -> absolutePoints(window, relation(window)).size()));
		assertFalse(onEdt(() -> RouteMenu.create(window.handler(), Collections.singletonList(relation(window))).isEnabled()));
	}

	/** 같은 두 상자 사이 같은 종류 선 여러 개는 순번으로 구별한다. 화살표 종류를 바꾸면 다른 관계라 경로가 이어지지 않는다. */
	@Test
	public void sameRelationsAreToldApartByOrdinalAndAChangedArrowIsANewRelation() throws Exception {
		final String code = "classDiagram\nclass A\nclass B\nA --> B\nA --> B\n";
		final Window window = open(code);
		List<String> shown = awaitCanvas(window.tab, null);
		final Point bend = onEdt(() -> {
			GridElement second = window.element(3);
			List<Point> points = absolutePoints(window, second);
			Point mid = new Point(round10((points.get(0).getX() + points.get(1).getX()) / 2 + 150), round10((points.get(0).getY() + points.get(1).getY()) / 2));
			setAbsolutePoints(window, second, Arrays.asList(points.get(0), mid, points.get(1)));
			release(second);
			return mid;
		});
		awaitCode(window, c -> c.contains("%% @route A B none dependency solid 1 "));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			assertEquals("첫 선은 그대로 곧다", 2, absolutePoints(window, window.element(2)).size());
			assertEquals(bend.toString(), absolutePoints(window, window.element(3)).get(1).toString());
			return null;
		});
		final String routed = onEdt(() -> window.code());
		onEdt(() -> {
			window.editor.getCodeArea().setText(routed.replace("A --> B\nA --> B\n", "A --> B\nA ..> B\n"));
			return null;
		});
		awaitCanvas(window.tab, shown);
		onEdt(() -> {
			assertEquals("화살표 종류를 바꾸면 경로가 이어지지 않는다", 2, absolutePoints(window, window.element(3)).size());
			assertTrue("옛 줄은 남는다", window.code().contains("%% @route A B none dependency solid 1 "));
			return null;
		});
	}

	/** 끝점을 상자에서 떼어 놓으면 가장 가까운 변에 붙여 적는다. */
	@Test
	public void aDetachedEndpointIsAttachedToTheNearestSide() throws Exception {
		final Window window = open(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			GridElement line = relation(window);
			List<Point> points = absolutePoints(window, line);
			Rectangle animal = boxBounds(window, 0);
			Point away = new Point(animal.getX() - 40, animal.getY() + 20);
			setAbsolutePoints(window, line, Arrays.asList(away, points.get(1)));
			release(line);
			return null;
		});
		awaitCode(window, c -> c.contains("%% @route " + ID + " left:20 "));
		awaitCanvas(window.tab, shown);
		onEdt(() -> {
			Rectangle animal = boxBounds(window, 0);
			assertEquals(new Point(animal.getX(), animal.getY() + 20).toString(), absolutePoints(window, relation(window)).get(0).toString());
			return null;
		});
	}

	@Test
	public void aVerticallyDetachedEndpointAttachesAgain() throws Exception {
		final Window window = open(CODE);
		awaitCanvas(window.tab, null);
		onEdt(() -> {
			GridElement line = relation(window);
			List<Point> points = absolutePoints(window, line);
			Point start = points.get(0);
			Rectangle animal = boxBounds(window, 0);
			assertEquals(animal.y + animal.height, start.getY());
			setAbsolutePoints(window, line, Arrays.asList(new Point(start.getX(), start.getY() + 30), points.get(1)));
			release(line);
			return null;
		});
		List<String> shown = onEdt(() -> {
			GridElement line = relation(window);
			List<Point> points = absolutePoints(window, line);
			assertTrue("끝점이 원래 상자에 다시 붙는다: " + points, onBorder(boxBounds(window, 0), points.get(0)));
			assertFalse(window.code().contains("%% @route"));
			assertFalse(DiagramApplier.of(window.handler()).hasCanvasOnlyEdits());
			List<String> attached = describe(window.tab);
			GridElement dog = window.element(1);
			Rectangle r = dog.getRectangle();
			dog.setLocation(r.x + 100, r.y + 50);
			Point end = points.get(1);
			setAbsolutePoints(window, line, Arrays.asList(points.get(0), new Point(end.getX() + 100, end.getY() + 50)));
			release(dog);
			return attached;
		});
		awaitCode(window, c -> c.contains("%% @layout Dog "));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			List<Point> points = absolutePoints(window, relation(window));
			assertTrue(onBorder(boxBounds(window, 0), points.get(0)));
			assertTrue(onBorder(boxBounds(window, 1), points.get(1)));
			assertFalse(window.code().contains("%% @route"));
			return null;
		});
		assertReopensTheSame(window, shown, "reattached.mmd");
	}

	@Test
	public void bendingOneLineKeepsTheFontSizeOfAnotherLine() throws Exception {
		final Window window = open("classDiagram\nA --> B : first link\nC --> D : second link\n");
		awaitCanvas(window.tab, null);
		GridElement first = onEdt(() -> {
			GridElement line = relation(window);
			line.setPanelAttributes(FontSizeMenu.withFontSize(line.getPanelAttributes(), 24));
			return line;
		});
		onEdt(() -> {
			assertEquals("24", first.getSetting("fontsize"));
			GridElement second = window.element(5);
			List<Point> points = absolutePoints(window, second);
			Point mid = new Point(round10((points.get(0).getX() + points.get(1).getX()) / 2 + 120), round10((points.get(0).getY() + points.get(1).getY()) / 2));
			setAbsolutePoints(window, second, Arrays.asList(points.get(0), mid, points.get(1)));
			release(second);
			return null;
		});
		String code = awaitCode(window, c -> c.contains("%% @route C D none dependency solid 0 "));
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
		while (onEdt(() -> relation(window) == first) && System.nanoTime() < deadline) {
			Thread.sleep(20);
		}
		onEdt(() -> {
			assertTrue("관계선이 다시 그려진다", relation(window) != first);
			assertEquals("24", relation(window).getSetting("fontsize"));
			assertTrue(DiagramApplier.of(window.handler()).hasCanvasOnlyEdits());
			return null;
		});
		assertFalse(code.contains("fontsize"));
		assertFalse(code.contains("%% @route A B "));
	}

	/** 다른 선을 편집해도 캔버스에서 고른 연결선 색을 잃지 않으며, 저장 안 되는 편집 경고는 유지한다. */
	@Test
	public void editingAnotherRouteKeepsTheRelationColorAndTheDiscardWarning() throws Exception {
		final Window window = open("classDiagram\nA --> B : first link\nC --> D : second link\n");
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			GridElement first = relation(window);
			first.setPanelAttributes(first.getPanelAttributes() + "\nfg=red");
			assertEquals("red", first.getSetting("fg"));
			GridElement second = window.element(5);
			List<Point> points = absolutePoints(window, second);
			Point mid = new Point(round10((points.get(0).getX() + points.get(1).getX()) / 2 + 120), round10((points.get(0).getY() + points.get(1).getY()) / 2));
			setAbsolutePoints(window, second, Arrays.asList(points.get(0), mid, points.get(1)));
			release(second);
			return null;
		});
		awaitCode(window, c -> c.contains("%% @route C D none dependency solid 0 "));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			assertEquals("다른 선을 꺾어도 첫 선의 색을 유지한다", "red", relation(window).getSetting("fg"));
			RouteMenu.create(window.handler(), Collections.singletonList(window.element(5))).doClick();
			return null;
		});
		awaitCode(window, c -> !c.contains("%% @route"));
		awaitCanvas(window.tab, shown);
		final File file = new File(folder.getRoot(), "relation-color.mmd");
		onEdt(() -> {
			assertEquals("다른 선을 자동 경로로 돌려도 색을 유지한다", "red", relation(window).getSetting("fg"));
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertTrue(window.editor.hasCanvasOnlyEdits(window.tab));
			assertFalse("색은 MMD에 저장되지 않아 닫기 전에 묻는다", window.controller.confirmClose(window.tab));
			assertEquals(1, window.dialogs.canvasQuestions);
			assertEquals("저장 때문에 색을 잃지 않는다", "red", relation(window).getSetting("fg"));
			return null;
		});
		assertFalse("연결선 색을 MMD 형식에 추가하지 않는다", MermaidFiles.read(file.toPath()).contains("red"));
		final Window reopened = open(MermaidFiles.read(file.toPath()));
		awaitCanvas(reopened.tab, null);
		assertEquals("다시 연 MMD는 원래 기본 색이다", null, onEdt(() -> relation(reopened).getSetting("fg")));
	}

	/** 화살표 종류가 바뀌면 다른 관계이므로 이전 선의 캔버스 색을 가져오지 않는다. */
	@Test
	public void changingAnArrowDoesNotCopyCanvasColorToTheNewRelation() throws Exception {
		final String code = "classDiagram\nA --> B\n";
		final Window window = open(code);
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			GridElement line = relation(window);
			line.setPanelAttributes(line.getPanelAttributes() + "\nfg=red");
			assertEquals("red", line.getSetting("fg"));
			window.editor.getCodeArea().setText(code.replace("-->", "..>"));
			return null;
		});
		awaitCanvas(window.tab, shown);
		assertEquals("관계 ID가 바뀐 새 선에는 색을 옮기지 않는다", null, onEdt(() -> relation(window).getSetting("fg")));
		assertFalse(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));
	}

	/** #109 A10: 빈 곳을 끌어 캔버스 전체를 옮긴 뒤 상자를 클릭만 하면 코드가 그대로다. 그 뒤 실제로 끈 상자만 @layout에 적힌다. */
	@Test
	public void clickingABoxAfterPanningTheCanvasChangesNothing() throws Exception {
		final String code = "classDiagram\nclass A\nclass B\n";
		final Window window = open(code);
		awaitCanvas(window.tab, null);
		final Rectangle panned = onEdt(() -> {
			// UMLet은 빈 곳을 끄는 동안 끌기 단계마다 모든 요소를 같은 만큼 옮기는 명령을 실행한다
			pan(window, 20, 0);
			pan(window, 20, 0);
			return boxBounds(window, box(window, "B"));
		});
		Thread.sleep(800);
		assertEquals("화면 이동만으로는 코드가 바뀌지 않는다", code, onEdt(() -> window.code()));
		onEdt(() -> {
			release(window.element(box(window, "A")));
			return null;
		});
		Thread.sleep(800);
		assertEquals("상자를 클릭만 했으므로 코드는 그대로다", code, onEdt(() -> window.code()));
		assertFalse(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));

		final Rectangle dragged = onEdt(() -> {
			GridElement a = window.element(box(window, "A"));
			drag(a, 30, 20);
			return boxBounds(window, box(window, "A"));
		});
		String after = awaitCode(window, c -> c.contains("%% @layout A "));
		assertTrue(after, after.contains("%% @layout A " + dragged.getX() + " " + dragged.getY() + "\n"));
		assertFalse("끌지 않은 B는 적지 않는다: " + after, after.contains("@layout B"));
		awaitCanvas(window.tab, null);
		assertEquals("B는 옮긴 화면 위치 그대로다", panned.toString(), onEdt(() -> boxBounds(window, box(window, "B"))).toString());
	}

	private Window open(final String code) throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(code);
			return null;
		});
		return window;
	}

	private void assertReopensTheSame(final Window window, final List<String> shown, String name) throws Exception {
		final File file = new File(folder.getRoot(), name);
		onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertEquals("저장할 때 다시 그리지 않는다", shown, describe(window.tab));
			assertFalse(window.editor.hasCanvasOnlyEdits(window.tab));
			return null;
		});
		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		assertEquals("다시 연 그림 == 저장한 그림", shown, awaitCanvas(second.tab, null));
	}

	private static GridElement relation(Window window) {
		for (GridElement element : window.handler().getDrawPanel().getGridElements()) {
			if (element.getPanelAttributes().startsWith("lt=")) {
				return element;
			}
		}
		throw new AssertionError("관계선이 없다");
	}

	private static String routeLine(String code) {
		for (String line : code.split("\n")) {
			if (line.startsWith("%% @route " + ID + " ")) {
				return line;
			}
		}
		throw new AssertionError("@route 줄이 없다: " + code);
	}

	private static int round10(int value) {
		return Math.round(value / 10f) * 10;
	}

	/** Ensures: 상자의 위치·크기(확대 100%, 원점 보정한 절대 px) */
	private static Rectangle boxBounds(Window window, int index) {
		DiagramHandler handler = window.handler();
		java.awt.Point origin = handler.getDrawPanel().getOriginAtDefaultZoom();
		Rectangle r = window.element(index).getRectangle();
		int g = handler.getGridSize();
		return new Rectangle(r.x * 10 / g + origin.x, r.y * 10 / g + origin.y, r.width * 10 / g, r.height * 10 / g);
	}

	private static boolean onBorder(Rectangle box, Point p) {
		boolean inX = p.getX() >= box.getX() && p.getX() <= box.getX() + box.getWidth();
		boolean inY = p.getY() >= box.getY() && p.getY() <= box.getY() + box.getHeight();
		return inX && inY && (p.getX() == box.getX() || p.getX() == box.getX() + box.getWidth() || p.getY() == box.getY() || p.getY() == box.getY() + box.getHeight());
	}

	/** Ensures: 선의 점들(확대 100%, 원점 보정한 절대 px) */
	private static List<Point> absolutePoints(Window window, GridElement line) {
		Point base = base(window, line);
		List<Point> result = new ArrayList<Point>();
		String[] parts = line.getAdditionalAttributes().split(";");
		for (int i = 0; i + 1 < parts.length; i += 2) {
			result.add(new Point(base.getX() + (int) Math.round(Double.parseDouble(parts[i])), base.getY() + (int) Math.round(Double.parseDouble(parts[i + 1]))));
		}
		return result;
	}

	/** 캔버스에서 선을 끌어 바꾼 것과 같다: 점들을 절대 좌표로 정한다. */
	private static void setAbsolutePoints(Window window, GridElement line, List<Point> points) {
		Point base = base(window, line);
		StringBuilder sb = new StringBuilder();
		for (Point p : points) {
			sb.append(sb.length() == 0 ? "" : ";").append(p.getX() - base.getX()).append(';').append(p.getY() - base.getY());
		}
		line.setAdditionalAttributes(sb.toString());
		line.updateModelFromText();
	}

	private static Point base(Window window, GridElement line) {
		DiagramHandler handler = window.handler();
		java.awt.Point origin = handler.getDrawPanel().getOriginAtDefaultZoom();
		Rectangle r = line.getRectangle();
		return new Point(r.x * 10 / handler.getGridSize() + origin.x, r.y * 10 / handler.getGridSize() + origin.y);
	}

	/** 그 요소를 마우스로 끌다 놓은 것과 같다(DiagramApplier.MoveListener에 그 요소가 출처인 놓기를 알린다). */
	private static void release(GridElement element) {
		Component component = (Component) element.getComponent();
		MouseEvent event = new MouseEvent(component, MouseEvent.MOUSE_RELEASED, 0, 0, 0, 0, 1, false);
		for (MouseListener listener : component.getMouseListeners()) {
			if (listener instanceof DiagramApplier.MoveListener) {
				listener.mousePressed(event);
				listener.mouseReleased(event);
			}
		}
	}

	/** 빈 곳을 끈 한 단계와 같다(UniversalListener.dragDiagram: 모든 요소를 옮기는 Move 명령 묶음). 확대 100% px. */
	private static void pan(Window window, int dx, int dy) {
		java.util.Vector<Command> moves = new java.util.Vector<Command>();
		for (GridElement element : window.handler().getDrawPanel().getGridElements()) {
			moves.add(new Move(Collections.<Direction> emptySet(), element, dx, dy, new Point(0, 0), false, false, true, StickableMap.EMPTY_MAP));
		}
		BaseGUI previous = CurrentGui.getInstance().getGui();
		CurrentGui.getInstance().setGui(new NoOpGui());
		try {
			window.handler().getController().executeCommand(new Macro(moves));
		} finally {
			CurrentGui.getInstance().setGui(previous);
		}
	}

	/** 그 요소를 눌러 (dx, dy) 옮기고 놓은 것과 같다. 확대 100% px. */
	private static void drag(GridElement element, int dx, int dy) {
		Component component = (Component) element.getComponent();
		MouseEvent event = new MouseEvent(component, MouseEvent.MOUSE_PRESSED, 0, 0, 0, 0, 1, false);
		for (MouseListener listener : component.getMouseListeners()) {
			if (listener instanceof DiagramApplier.MoveListener) {
				listener.mousePressed(event);
				Rectangle r = element.getRectangle();
				element.setLocation(r.x + dx, r.y + dy);
				listener.mouseReleased(event);
			}
		}
	}

	/** Ensures: 패널 글 첫 줄이 굵은 name(*name*)인 요소의 순번 */
	private static int box(Window window, String name) {
		List<GridElement> elements = window.handler().getDrawPanel().getGridElements();
		for (int i = 0; i < elements.size(); i++) {
			if (elements.get(i).getPanelAttributes().split("\n")[0].trim().equals("*" + name + "*")) {
				return i;
			}
		}
		throw new AssertionError("상자가 없다: " + name);
	}

	private static String awaitCode(final Window window, Predicate<String> condition) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
		String code = null;
		while (System.nanoTime() < deadline) {
			code = onEdt(() -> window.code());
			if (condition.test(code)) {
				return code;
			}
			Thread.sleep(20);
		}
		throw new AssertionError("코드가 바뀌지 않았다: " + code);
	}

	/** Waits until the canvas shows generated elements different from before; returns "x,y,w,h,text" per element (absolute, 100%). */
	private static List<String> awaitCanvas(final JScrollPane tab, final List<String> before) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
		List<String> now = null;
		while (System.nanoTime() < deadline) {
			now = onEdt(() -> describe(tab));
			if (!now.isEmpty() && !now.equals(before)) {
				Thread.sleep(400); // 해석 대기(300ms 조용함)를 넘겨 같은 그림인지 본다
				List<String> again = onEdt(() -> describe(tab));
				if (again.equals(now)) {
					return now;
				}
			}
			Thread.sleep(20);
		}
		throw new AssertionError("캔버스가 그려지지 않았다: " + now);
	}

	private static List<String> describe(JScrollPane tab) {
		DiagramHandler handler = UmletTabs.handlerOf(tab);
		DrawPanel panel = handler.getDrawPanel();
		java.awt.Point origin = panel.getOriginAtDefaultZoom();
		List<String> result = new ArrayList<String>();
		int scale = handler.getGridSize();
		for (GridElement element : panel.getGridElements()) {
			result.add((element.getRectangle().x * Constants.DEFAULTGRIDSIZE / scale + origin.x) + ","
					+ (element.getRectangle().y * Constants.DEFAULTGRIDSIZE / scale + origin.y) + ","
					+ element.getRectangle().width * Constants.DEFAULTGRIDSIZE / scale + ","
					+ element.getRectangle().height * Constants.DEFAULTGRIDSIZE / scale + ","
					+ element.getPanelAttributes().replace('\n', '|') + "," + element.getAdditionalAttributes());
		}
		return result;
	}

	private static Path findBridgeDirectory() {
		for (Path dir = Paths.get(System.getProperty("user.dir")).toAbsolutePath(); dir != null; dir = dir.getParent()) {
			if (Files.isDirectory(dir.resolve("mermaid-bridge"))) {
				return dir.resolve("mermaid-bridge");
			}
		}
		return null;
	}

	private static boolean nodeWorks() {
		try {
			Process process = new ProcessBuilder("node", "-v").redirectErrorStream(true).start();
			process.getInputStream().close();
			if (!process.waitFor(10, TimeUnit.SECONDS)) {
				process.destroyForcibly();
				return false;
			}
			return process.exitValue() == 0;
		} catch (IOException e) {
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeLater(future);
		return future.get(WAIT_SECONDS, TimeUnit.SECONDS);
	}
}
