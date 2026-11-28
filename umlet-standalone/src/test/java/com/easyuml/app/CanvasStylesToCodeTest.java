package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.event.MouseListener;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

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
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.interfaces.GridElement;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.CurrentGui;
import com.baselet.gui.command.ChangeElementSetting;
import com.baselet.gui.command.ChangePanelAttributes;
import com.baselet.gui.command.Command;
import com.easyuml.parser.NodeMermaidParser;

/**
 * #45 끝에서 끝까지: 진짜 파서와 UMLet 캔버스에서 크기·클래스 색·글자 크기를 바꾸면 그 즉시 코드(%% @size, style, %% @font)에
 * 적히고, 다른 상자를 옮겨 다시 그려도 남고, 저장한 뒤 새 창에서 열면 같은 그림이 된다.
 * Node나 빌드한 브리지가 없으면 NodeMermaidParserTest처럼 건너뛴다.
 */
public class CanvasStylesToCodeTest {

	private static final long WAIT_SECONDS = 20;
	private static final String CLASS_CODE = "classDiagram\nclass Animal {\n  +String name\n}\nclass Dog\nAnimal <|-- Dog\n";
	private static final String SEQUENCE_CODE = "sequenceDiagram\nparticipant A as 앨리스\nactor B as Bob\nA->>B: 안녕\nB-->>A: 응답\n";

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

	/** 이슈 검증 1·2: 편집 → 다른 상자 이동 → 편집 유지, 편집 → 저장 → 다시 열기 → 같은 그림. */
	@Test
	public void classBoxEditsGoIntoTheCodeAndSurviveRedrawsSaveAndReopen() throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(CLASS_CODE);
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);

		// 크기: 마우스로 끌어 키우고 놓는다
		onEdt(() -> {
			GridElement animal = window.element(0);
			Rectangle r = animal.getRectangle();
			animal.setRectangle(new Rectangle(r.x, r.y, r.width + 100, r.height + 40));
			release(animal);
			return null;
		});
		String code = awaitCode(window, c -> c.contains("%% @size Animal "));
		final int[] size = sizeOf(code, "Animal");
		shown = awaitCanvas(window.tab, shown);
		assertEquals("다시 그린 상자 크기 == 적은 크기: " + shown, size[0] + "," + size[1], part(shown.get(0), 2) + "," + part(shown.get(0), 3));

		// 클래스 색: 오른쪽 단추 메뉴의 배경색·글자색과 같은 명령
		onEdt(() -> {
			execute(window, new ChangeElementSetting("bg", "RED", Collections.singletonList(window.element(0))));
			return null;
		});
		awaitCode(window, c -> c.contains("style Animal fill:red"));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			execute(window, new ChangeElementSetting("fg", "#336699", Collections.singletonList(window.element(1))));
			return null;
		});
		awaitCode(window, c -> c.contains("style Dog stroke:#336699"));
		shown = awaitCanvas(window.tab, shown);

		// 글자 크기: 글자 크기 메뉴와 같은 명령
		onEdt(() -> {
			GridElement dog = window.element(1);
			String old = dog.getPanelAttributes();
			execute(window, new ChangePanelAttributes(dog, old, FontSizeMenu.withFontSize(old, 20), 0, 0));
			return null;
		});
		code = awaitCode(window, c -> c.contains("%% @font Dog 20"));
		shown = awaitCanvas(window.tab, shown);
		assertTrue(shown.get(0), shown.get(0).contains("bg=red"));
		assertTrue(shown.get(1), shown.get(1).contains("fg=#336699") && shown.get(1).contains("fontsize=20"));
		assertFalse("모두 코드에 적혔으므로 캔버스에만 있는 편집이 없다", onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));

		// 이슈 검증 1: 다른 상자를 옮겨 다시 그려도 꾸밈이 남는다
		final List<String> beforeMove = shown;
		onEdt(() -> {
			window.editor.onBoxesMoved(window.tab, Collections.singletonMap("Dog", new Point(400, 300)));
			return null;
		});
		shown = awaitCanvas(window.tab, beforeMove);
		assertEquals("Animal 상자는 그대로", beforeMove.get(0), shown.get(0));
		assertTrue(shown.get(1), shown.get(1).startsWith("400,300,") && shown.get(1).contains("fg=#336699") && shown.get(1).contains("fontsize=20"));

		// 이슈 검증 2: 저장 → 새 창에서 열기 → 같은 그림
		final File file = new File(folder.getRoot(), "styled.mmd");
		final List<String> saved = shown;
		final String savedCode = onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertEquals("저장할 때 다시 그리지 않는다", saved, describe(window.tab));
			assertTrue(window.controller.confirmClose(window.tab));
			assertEquals("저장되는 꾸밈은 닫을 때 묻지 않는다", 0, window.dialogs.canvasQuestions);
			return window.code();
		});
		assertEquals(savedCode, MermaidFiles.read(file.toPath()));
		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		assertEquals("다시 연 그림 == 저장한 그림", saved, awaitCanvas(second.tab, null));
		assertFalse(onEdt(() -> second.editor.hasCanvasOnlyEdits(second.tab)));
	}

	/** PR #59 리뷰 3번: 모서리 끌기에서 위치와 크기를 함께 적고 저장·재열기까지 보존한다. */
	@Test
	public void classCornerResizeKeepsBothPositionAndSize() throws Exception {
		assertCornerResizeRoundTrip(CLASS_CODE + "style Animal fill:red\n%% @font Animal 18\n", "Animal");
	}

	/** 참여자 머리 상자도 같은 app 이벤트 경로에서 위치와 크기를 함께 적는다. */
	@Test
	public void participantCornerResizeKeepsBothPositionAndSize() throws Exception {
		assertCornerResizeRoundTrip(SEQUENCE_CODE + "%% @font A 18\n", "A");
	}

	private void assertCornerResizeRoundTrip(String source, String name) throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(source);
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		// 처음에는 주석을 추가하고, 두 번째 끌기에서는 기존 두 주석을 모두 갱신해야 한다.
		for (int drag = 0; drag < 2; drag++) {
			final List<String> before = shown;
			final int x = Integer.parseInt(part(before.get(0), 0)) - 40;
			final int y = Integer.parseInt(part(before.get(0), 1)) - 20;
			final int width = Integer.parseInt(part(before.get(0), 2)) + 40;
			final int height = Integer.parseInt(part(before.get(0), 3)) + 20;
			onEdt(() -> {
				GridElement box = window.element(0);
				Rectangle r = box.getRectangle();
				box.setRectangle(new Rectangle(r.x - 40, r.y - 20, r.width + 40, r.height + 20));
				release(box);
				return null;
			});
			final String layoutLine = "%% @layout " + name + " " + x + " " + y;
			final String sizeLine = "%% @size " + name + " " + width + " " + height;
			String code = awaitCode(window, c -> c.contains(layoutLine + "\n") && c.contains(sizeLine + "\n"));
			assertEquals("위치·크기 주석 외의 원문을 보존한다", source, code.replace(layoutLine + "\n", "").replace(sizeLine + "\n", ""));
			shown = awaitCanvas(window.tab, before);
			assertTrue("모서리를 놓은 위치·크기로 다시 그린다: " + shown,
					shown.get(0).startsWith(x + "," + y + "," + width + "," + height + ","));
			assertFalse(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));
		}
		final List<String> saved = shown;
		final File file = new File(folder.getRoot(), "corner-" + name + ".mmd");
		final String savedCode = onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertEquals("저장할 때 그림을 바꾸지 않는다", saved, describe(window.tab));
			assertTrue(window.controller.confirmClose(window.tab));
			assertEquals(0, window.dialogs.canvasQuestions);
			return window.code();
		});
		assertEquals(savedCode, MermaidFiles.read(file.toPath()));
		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		assertEquals("새 탭에서 위치·크기·꾸밈·연결선까지 복원한다", saved, awaitCanvas(second.tab, null));
		assertFalse(onEdt(() -> second.editor.hasCanvasOnlyEdits(second.tab)));
	}

	/** 이슈 "코드를 고쳤을 때 규칙" 1~5: 같은 요소는 꾸밈 유지, 새 요소는 기본 모양, 사라졌다 돌아오면 꾸밈도 돌아옴, 이름 변경은 새 요소, 내용이 늘면 키움. */
	@Test
	public void codeEditsFollowTheRulesOfTheIssue() throws Exception {
		final Window window = onEdt(() -> new Window());
		final String styled = CLASS_CODE + "%% @size Animal 300 120\n%% @font Dog 18\nstyle Animal fill:yellow\nstyle Dog fill:#ccffcc\n";
		onEdt(() -> {
			window.editor.getCodeArea().setText(styled);
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		assertTrue(shown.get(0), shown.get(0).contains(",300,120,") && shown.get(0).contains("bg=yellow"));
		assertTrue(shown.get(1), shown.get(1).contains("fontsize=18") && shown.get(1).contains("bg=#ccffcc"));

		// 1. 같은 요소: 멤버를 더해도 크기·색 유지
		onEdt(() -> {
			window.editor.getCodeArea().setText(styled.replace("  +String name\n", "  +String name\n  +int age\n"));
			return null;
		});
		shown = awaitCanvas(window.tab, shown);
		assertTrue(shown.get(0), shown.get(0).contains(",300,120,") && shown.get(0).contains("+int age") && shown.get(0).contains("bg=yellow"));

		// 5. 내용이 손으로 정한 크기를 넘으면 필요한 만큼 키운다
		onEdt(() -> {
			window.editor.getCodeArea().setText(styled.replace("  +String name\n", "  +String aVeryVeryVeryLongMemberNameThatDoesNotFitInThreeHundredPixels\n"));
			return null;
		});
		shown = awaitCanvas(window.tab, shown);
		assertTrue("너비가 300보다 커야 한다: " + shown.get(0), Integer.parseInt(part(shown.get(0), 2)) > 300);

		// 3. 사라졌다 돌아오면 꾸밈도 돌아온다(주석·style 줄은 남는다)
		final String withoutDog = styled.replace("class Dog\n", "").replace("Animal <|-- Dog\n", "");
		onEdt(() -> {
			window.editor.getCodeArea().setText(withoutDog);
			return null;
		});
		shown = awaitCanvas(window.tab, shown);
		for (String element : shown) {
			assertFalse("Dog가 화면에서 지워진다: " + element, element.endsWith("|*Dog*") || element.contains("*Dog*|"));
		}
		onEdt(() -> {
			window.editor.getCodeArea().setText(styled);
			return null;
		});
		shown = awaitCanvas(window.tab, shown);
		assertTrue("되돌린 Dog의 꾸밈: " + shown, shown.get(1).contains("fontsize=18") && shown.get(1).contains("bg=#ccffcc"));

		// 4·2. 이름을 바꾸면 새 요소: 기본 모양으로 그리고, 옛 이름의 줄은 남는다
		final String renamed = styled.replace("class Dog\n", "class Puppy\n").replace("Animal <|-- Dog\n", "Animal <|-- Puppy\n");
		onEdt(() -> {
			window.editor.getCodeArea().setText(renamed);
			return null;
		});
		shown = awaitCanvas(window.tab, shown);
		String puppy = null;
		for (String element : shown) {
			if (element.contains("*Puppy*")) {
				puppy = element;
			}
		}
		assertTrue("Puppy는 기본 모양: " + puppy, puppy != null && !puppy.contains("fontsize=") && !puppy.contains("bg="));
		assertTrue(onEdt(() -> window.code()).contains("%% @font Dog 18"));
	}

	/** 기본 색·기본 글자 크기로 되돌리면 코드의 style 속성과 @font 줄이 사라진다. */
	@Test
	public void backToDefaultsRemovesTheLines() throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(CLASS_CODE + "%% @font Animal 20\nstyle Animal fill:red\n");
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			execute(window, new ChangeElementSetting("bg", null, Collections.singletonList(window.element(0))));
			return null;
		});
		awaitCode(window, c -> !c.contains("style Animal"));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			GridElement animal = window.element(0);
			String old = animal.getPanelAttributes();
			execute(window, new ChangePanelAttributes(animal, old, FontSizeMenu.withFontSize(old, 14), 0, 0));
			return null;
		});
		String code = awaitCode(window, c -> !c.contains("@font"));
		assertEquals(CLASS_CODE, code);
		shown = awaitCanvas(window.tab, shown);
		assertFalse(shown.get(0), shown.get(0).contains("bg=") || shown.get(0).contains("fontsize="));
	}

	/** classDef가 준 색은 기본으로 되돌릴 수 없으므로 캔버스에만 있는 편집으로 남아, 닫을 때 묻는다. */
	@Test
	public void aColorThatCannotBeWrittenStaysACanvasOnlyEdit() throws Exception {
		final Window window = onEdt(() -> new Window());
		final String code = CLASS_CODE + "cssClass \"Animal\" warm\nclassDef warm fill:#fdd\n";
		onEdt(() -> {
			window.editor.getCodeArea().setText(code);
			return null;
		});
		awaitCanvas(window.tab, null);
		onEdt(() -> {
			execute(window, new ChangeElementSetting("bg", null, Collections.singletonList(window.element(0))));
			return null;
		});
		Thread.sleep(800);
		onEdt(() -> {
			assertEquals("코드는 그대로", code, window.code());
			assertTrue(window.editor.hasCanvasOnlyEdits(window.tab));
			return null;
		});
	}

	/** #109 B1: 저장이 @layout 줄을 넣어 style 줄 위치가 밀려도, 저장 뒤 캔버스에서 바꾼 색이 코드에 들어가고 다시 그려도 남는다. */
	@Test
	public void colorAfterSaveUsesCurrentRanges() throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText("classDiagram\nclass A\nstyle A fill:red\n");
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		final File file = new File(folder.getRoot(), "red.mmd");
		final String saved = onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			return window.code();
		});
		assertTrue("저장이 @layout 줄을 넣는다: " + saved, saved.contains("%% @layout A "));
		onEdt(() -> {
			execute(window, new ChangeElementSetting("bg", "BLUE", Collections.singletonList(window.element(0))));
			return null;
		});
		String code = awaitCode(window, c -> !c.equals(saved));
		assertEquals(saved.replace("fill:red", "fill:blue"), code);
		shown = awaitCanvas(window.tab, shown);
		assertTrue(shown.get(0), shown.get(0).contains("bg=blue"));
		assertFalse(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));

		onEdt(() -> {
			window.editor.getCodeArea().setText(window.code() + "class B\n");
			return null;
		});
		shown = awaitCanvas(window.tab, shown);
		assertTrue("코드를 고쳐 다시 그려도 A는 파랑: " + shown.get(0), shown.get(0).contains("bg=blue"));
	}

	/** #109 B1: style 줄이 없는 클래스의 색은 마지막 style 줄 다음에 새 줄로 들어간다. 저장으로 밀린 위치에 끼어들지 않는다. */
	@Test
	public void aNewStyleLineAfterSaveGoesAfterTheLastStyleLine() throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText("classDiagram\nclass A\nclass B\nstyle B fill:red\n");
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		final File file = new File(folder.getRoot(), "b.mmd");
		final String saved = onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			return window.code();
		});
		onEdt(() -> {
			execute(window, new ChangeElementSetting("bg", "BLUE", Collections.singletonList(window.element(0))));
			return null;
		});
		String code = awaitCode(window, c -> !c.equals(saved));
		assertEquals(saved + "style A fill:blue\n", code);
		shown = awaitCanvas(window.tab, shown);
		assertTrue(shown.get(0), shown.get(0).contains("bg=blue"));
		assertTrue(shown.get(1), shown.get(1).contains("bg=red"));
	}

	/** #109 B1: 앞 색 편집을 아직 해석하기 전에 다른 상자의 색을 바꿔도 두 색이 모두 코드에 들어간다. */
	@Test
	public void rapidColorEditsUseCurrentRanges() throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText("classDiagram\nclass A\nclass B\nstyle A fill:red\n");
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			execute(window, new ChangeElementSetting("bg", "YELLOW", Collections.singletonList(window.element(0))));
			SwingUtilities.invokeLater(() -> execute(window, new ChangeElementSetting("bg", "BLUE", Collections.singletonList(window.element(1)))));
			return null;
		});
		String code = awaitCode(window, c -> c.contains("style B fill:blue"));
		assertEquals("classDiagram\nclass A\nclass B\nstyle A fill:yellow\nstyle B fill:blue\n", code);
		shown = awaitCanvas(window.tab, shown);
		assertTrue(shown.get(0), shown.get(0).contains("bg=yellow"));
		assertTrue(shown.get(1), shown.get(1).contains("bg=blue"));
		assertFalse(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));
	}

	/** #109 B1: 미뤄 둔 색이 있는 채로 다시 저장해도 코드가 깨지지 않고, 그 색은 이어서 코드에 들어간다. */
	@Test
	public void savingAgainWhileAColorWaitsKeepsTheCodeValid() throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText("classDiagram\nclass A\nclass B\nstyle B fill:red\n");
			return null;
		});
		awaitCanvas(window.tab, null);
		final File file = new File(folder.getRoot(), "twice.mmd");
		onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			// 색을 바꾸고 해석이 오기 전에 바로 다시 저장한다
			execute(window, new ChangeElementSetting("bg", "BLUE", Collections.singletonList(window.element(0))));
			window.element(1).setLocation(window.element(1).getRectangle().x + 40, window.element(1).getRectangle().y);
			assertTrue(window.controller.save());
			return null;
		});
		String savedFile = MermaidFiles.read(file.toPath());
		assertTrue("두 번째 저장은 옮긴 위치를 적는다: " + savedFile, savedFile.contains("%% @layout B 200 20"));
		assertTrue("style 줄은 그대로다: " + savedFile, savedFile.endsWith("class A\nclass B\nstyle B fill:red\n"));
		String code = awaitCode(window, c -> c.contains("style A fill:blue"));
		assertEquals(savedFile + "style A fill:blue\n", code);
		assertTrue("저장 뒤 코드가 바뀌었으므로 저장할 것이 있다", onEdt(() -> window.editor.isModified(window.tab)));
	}

	/** #106 A3: 한글 클래스의 색을 바꿔도 코드는 해석 가능한 채로 남고, 캔버스 전용 편집으로 센다. */
	@Test
	public void aKoreanClassColorStaysOnTheCanvasAndKeepsTheCodeParseable() throws Exception {
		final Window window = onEdt(() -> new Window());
		final String code = "classDiagram\nclass 동물\n";
		onEdt(() -> {
			window.editor.getCodeArea().setText(code);
			return null;
		});
		awaitCanvas(window.tab, null);
		onEdt(() -> {
			execute(window, new ChangeElementSetting("bg", "RED", Collections.singletonList(window.element(0))));
			return null;
		});
		Thread.sleep(800);
		assertEquals(code, onEdt(() -> window.code()));
		assertTrue("해석 오류가 없다", onEdt(() -> window.editor.getStatusText()).trim().isEmpty());
		assertTrue(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));
	}

	/** 시퀀스 참여자 머리 상자의 크기·글자 크기도 코드에 적히고, 저장 → 다시 열기 하면 같은 그림이다. */
	@Test
	public void participantHeadSizeAndFontGoIntoTheCodeAndReopenTheSame() throws Exception {
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(SEQUENCE_CODE);
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			GridElement head = window.element(0);
			Rectangle r = head.getRectangle();
			head.setRectangle(new Rectangle(r.x, r.y, r.width + 60, r.height + 20));
			release(head);
			return null;
		});
		awaitCode(window, c -> c.contains("%% @size A "));
		shown = awaitCanvas(window.tab, shown);
		onEdt(() -> {
			GridElement head = window.element(1);
			String old = head.getPanelAttributes();
			execute(window, new ChangePanelAttributes(head, old, FontSizeMenu.withFontSize(old, 18), 0, 0));
			return null;
		});
		awaitCode(window, c -> c.contains("%% @font B 18"));
		shown = awaitCanvas(window.tab, shown);
		assertFalse(onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));

		final File file = new File(folder.getRoot(), "seq.mmd");
		final List<String> saved = shown;
		onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			return null;
		});
		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		assertEquals(saved, awaitCanvas(second.tab, null));
	}

	/** 저장할 때, 코드만으로 다시 그리면 달라질 상자 크기(멤버를 지워도 이전 너비를 지킨 상자)를 @size로 적는다. */
	@Test
	public void saveWritesBoxSizesThatTheCodeAloneWouldNotReproduce() throws Exception {
		final Window window = onEdt(() -> new Window());
		final String wide = "classDiagram\nclass Animal {\n  +String aVeryVeryVeryLongMemberName\n}\nclass Dog\nAnimal <|-- Dog\n";
		onEdt(() -> {
			window.editor.getCodeArea().setText(wide);
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		onEdt(() -> {
			window.editor.getCodeArea().setText(CLASS_CODE);
			return null;
		});
		shown = awaitCanvas(window.tab, shown);
		final File file = new File(folder.getRoot(), "shrunk.mmd");
		final List<String> saved = shown;
		onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertTrue("이전 너비를 지킨 Animal의 크기를 적는다: " + window.code(), window.code().contains("%% @size Animal "));
			assertFalse("Dog는 코드만으로 같은 크기라 적지 않는다", window.code().contains("%% @size Dog "));
			return null;
		});
		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		assertEquals(saved, awaitCanvas(second.tab, null));
	}

	/**
	 * 오른쪽 단추 메뉴(배경색·글자색)와 글자 크기 메뉴처럼 UMLet 명령으로 바꾼다.
	 * 명령은 끝에서 GUI 자리를 부르므로 그동안만 빈 GUI를 둔다.
	 */
	private static void execute(Window window, Command command) {
		BaseGUI previous = CurrentGui.getInstance().getGui();
		CurrentGui.getInstance().setGui(new NoOpGui());
		try {
			window.handler().getController().executeCommand(command);
		} finally {
			CurrentGui.getInstance().setGui(previous);
		}
	}

	/** 마우스 놓기 감지(DiagramApplier.MoveListener)를 부른다. 크기 끌기가 끝난 때와 같다. */
	private static void release(GridElement element) {
		for (MouseListener listener : ((Component) element.getComponent()).getMouseListeners()) {
			if (listener instanceof DiagramApplier.MoveListener) {
				listener.mousePressed(null);
				listener.mouseReleased(null);
			}
		}
	}

	private static int[] sizeOf(String code, String name) {
		for (String line : code.split("\n")) {
			String[] parts = line.trim().split("\\s+");
			if (parts.length == 5 && parts[1].equals("@size") && parts[2].equals(name)) {
				return new int[] { Integer.parseInt(parts[3]), Integer.parseInt(parts[4]) };
			}
		}
		throw new AssertionError("@size " + name + " 줄이 없다: " + code);
	}

	private static String part(String described, int index) {
		return described.split(",")[index];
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
