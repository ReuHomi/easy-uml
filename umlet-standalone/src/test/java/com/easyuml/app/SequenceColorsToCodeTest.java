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
import com.baselet.gui.command.Command;
import com.easyuml.parser.NodeMermaidParser;

/**
 * 시퀀스 색 저장(`%% @style`) 끝에서 끝: 진짜 파서와 UMLet 캔버스에서 색을 바꾸면 코드에 줄이 적히고,
 * 다시 그려도·저장 뒤 새 창에서 열어도 같은 색이며, 닫을 때 경고가 없다.
 * Node나 빌드한 브리지가 없으면 CanvasStylesToCodeTest처럼 건너뛴다.
 * 번호는 모델 statements의 0부터 센 위치다: 기본 코드 C에서 message:0, activation:1, frame:2, message:3, note:6.
 */
public class SequenceColorsToCodeTest {

	private static final long WAIT_SECONDS = 20;
	private static final String CODE = "sequenceDiagram\n  participant A as 앱\n  participant S as 서버\n  A->>+S: 요청\n"
			+ "  alt 성공\n    S-->>A: 응답\n  end\n  deactivate S\n  Note right of S: 메모\n";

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

		String code() {
			return editor.getCodeText();
		}

		/** 패널 글에 snippet이 든 첫 요소. 없으면 AssertionError. */
		GridElement element(String snippet) {
			for (GridElement element : handler().getDrawPanel().getGridElements()) {
				if (element.getPanelAttributes().contains(snippet)) {
					return element;
				}
			}
			throw new AssertionError("패널 글에 \"" + snippet + "\"가 든 요소가 없다: " + describe(tab));
		}

		/** group=seq-<name>에 든 요소 모두(머리 상자·몸통·활성 막대). 색 메뉴로 묶음 하나를 고르면 이 요소들이 함께 바뀐다. */
		List<GridElement> group(String name) {
			List<GridElement> result = new ArrayList<GridElement>();
			for (GridElement element : handler().getDrawPanel().getGridElements()) {
				if (element.getPanelAttributes().contains("group=seq-" + name)) {
					result.add(element);
				}
			}
			return result;
		}

		boolean canvasOnlyEdits() throws Exception {
			return onEdt(() -> editor.hasCanvasOnlyEdits(tab));
		}

		void setCode(String text) throws Exception {
			onEdt(() -> {
				editor.getCodeArea().setText(text);
				return null;
			});
		}

		void color(String key, String value, GridElement... elements) throws Exception {
			onEdt(() -> {
				execute(this, new ChangeElementSetting(key, value, Arrays.asList(elements)));
				return null;
			});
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

	private static String withLines(String code, String... lines) {
		return code.replace("sequenceDiagram\n", "sequenceDiagram\n" + String.join("\n", lines) + "\n");
	}

	private static List<String> shownWith(List<String> shown, String snippet) {
		List<String> result = new ArrayList<String>();
		for (String element : shown) {
			if (element.contains(snippet)) {
				result.add(element);
			}
		}
		return result;
	}

	/** 테스트 2·5: 머리 상자 색 → 코드 한 줄 → 다시 그린 패널 글에 bg=. 기본색으로 되돌리면 줄이 사라져 코드가 C와 같다. */
	@Test
	public void headBoxColorGoesIntoTheCodeAndBackToDefaultRemovesTheLine() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		assertEquals("머리 2 + 몸통 2 + 메시지 2 + 활성 막대 + 틀 + 메모", 9, shown.size());

		window.color("bg", "#f3dfaf", window.element("서버"));
		String code = awaitCode(window, c -> c.contains("%% @style S fill:#f3dfaf\n"));
		assertEquals("한 줄만 선언 줄 다음에 더한다", withLines(CODE, "%% @style S fill:#f3dfaf"), code);
		shown = awaitCanvas(window.tab, shown);
		assertTrue(shown.toString(), shownWith(shown, "서버").get(0).contains("bg=#f3dfaf"));
		assertFalse("적었으므로 캔버스에만 있는 편집이 아니다", window.canvasOnlyEdits());

		window.color("bg", null, window.element("서버"));
		assertEquals("되돌리면 줄이 사라진다", CODE, awaitCode(window, c -> !c.contains("@style")));
		shown = awaitCanvas(window.tab, shown);
		assertFalse(shownWith(shown, "서버").get(0), shownWith(shown, "서버").get(0).contains("bg="));
		assertFalse(window.canvasOnlyEdits());
	}

	/** 테스트 3·4: 메모(note:6), 묶음 틀(frame:2), 메시지 선(message:0 stroke) 색 → 각각 한 줄. */
	@Test
	public void noteFrameAndMessageColorsEachGetOneLine() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		List<String> shown = awaitCanvas(window.tab, null);

		window.color("bg", "YELLOW", window.element("메모"));
		awaitCode(window, c -> c.contains("%% @style note:6 fill:yellow\n"));
		shown = awaitCanvas(window.tab, shown);
		window.color("bg", "#ccffcc", window.element("alt"));
		awaitCode(window, c -> c.contains("%% @style frame:2 fill:#ccffcc\n"));
		shown = awaitCanvas(window.tab, shown);
		window.color("fg", "BLUE", window.element("lt=->>>\n요청"));
		String code = awaitCode(window, c -> c.contains("%% @style message:0 stroke:blue\n"));
		shown = awaitCanvas(window.tab, shown);

		assertEquals(withLines(CODE, "%% @style note:6 fill:yellow", "%% @style frame:2 fill:#ccffcc", "%% @style message:0 stroke:blue"), code);
		assertTrue(shownWith(shown, "메모").get(0), shownWith(shown, "메모").get(0).contains("bg=yellow"));
		assertTrue(shownWith(shown, "alt").get(0), shownWith(shown, "alt").get(0).contains("bg=#ccffcc"));
		assertTrue(shownWith(shown, "요청").get(0), shownWith(shown, "요청").get(0).contains("fg=blue"));
		assertFalse(window.canvasOnlyEdits());
	}

	/** 메시지 선의 배경은 그려지지 않아 코드에 적지 않는다. 캔버스에만 있는 편집으로 남아 닫을 때 묻는다. */
	@Test
	public void aMessageBackgroundIsNotWrittenAndStaysACanvasOnlyEdit() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		awaitCanvas(window.tab, null);
		window.color("bg", "RED", window.element("lt=->>>\n요청"));
		Thread.sleep(800);
		assertEquals("코드는 그대로", CODE, window.code());
		assertTrue(window.canvasOnlyEdits());
	}

	/** 테스트 6: 색 → .mmd 저장 → 새 창에서 열기 → 두 요소의 색이 같고 닫기 경고가 없다. */
	@Test
	public void savedColorsComeBackInANewWindowWithoutAClosingQuestion() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		window.color("bg", "#f3dfaf", window.element("서버"));
		awaitCode(window, c -> c.contains("@style S "));
		shown = awaitCanvas(window.tab, shown);
		window.color("bg", "YELLOW", window.element("메모"));
		awaitCode(window, c -> c.contains("@style note:6 "));
		shown = awaitCanvas(window.tab, shown);

		final File file = new File(folder.getRoot(), "colors.mmd");
		final List<String> saved = shown;
		final String savedCode = onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertEquals("저장할 때 다시 그리지 않는다", saved, describe(window.tab));
			assertTrue(window.controller.confirmClose(window.tab));
			assertEquals("색 때문에 닫을 때 묻지 않는다", 0, window.dialogs.canvasQuestions);
			return window.code();
		});
		assertTrue("저장할 때 위치 줄도 적힌다: " + savedCode, savedCode.contains("%% @layout A "));
		assertEquals("위치 줄을 빼면 색 줄 둘만 더해진 코드", withLines(CODE, "%% @style S fill:#f3dfaf", "%% @style note:6 fill:yellow"),
				savedCode.replaceAll("%% @layout [^\n]*\n", ""));
		assertEquals(savedCode, MermaidFiles.read(file.toPath()));

		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		List<String> reopened = awaitCanvas(second.tab, null);
		assertEquals("다시 연 그림 == 저장한 그림", saved, reopened);
		assertTrue(shownWith(reopened, "서버").get(0).contains("bg=#f3dfaf"));
		assertTrue(shownWith(reopened, "메모").get(0).contains("bg=yellow"));
		assertFalse(second.canvasOnlyEdits());
		onEdt(() -> {
			assertTrue(second.controller.confirmClose(second.tab));
			assertEquals(0, second.dialogs.canvasQuestions);
			return null;
		});
	}

	/** 색을 코드에 적은 뒤 다른 상자를 옮겨 다시 그려도 색이 남는다. */
	@Test
	public void colorsSurviveAnotherBoxBeingMoved() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		window.color("bg", "#f3dfaf", window.element("서버"));
		awaitCode(window, c -> c.contains("@style S "));
		shown = awaitCanvas(window.tab, shown);
		window.color("bg", "YELLOW", window.element("메모"));
		awaitCode(window, c -> c.contains("@style note:6 "));
		shown = awaitCanvas(window.tab, shown);

		final List<String> before = shown;
		onEdt(() -> {
			window.editor.onBoxesMoved(window.tab, Collections.singletonMap("A", new Point(300, 200)));
			return null;
		});
		shown = awaitCanvas(window.tab, before);
		assertTrue(shownWith(shown, "서버").get(0), shownWith(shown, "서버").get(0).contains("bg=#f3dfaf"));
		assertTrue(shownWith(shown, "메모").get(0), shownWith(shown, "메모").get(0).contains("bg=yellow"));
		assertFalse(window.canvasOnlyEdits());
	}

	/** 할 일 3: 색이 그대로면 코드를 건드리지 않는다. 캔버스에서 머리 상자를 끌어 옮기기만 하면 @layout 줄만 생기고 @style 줄은 생기지 않는다. 있던 @style 줄도 그대로다. */
	@Test
	public void movingABoxOnTheCanvasWritesNoStyleLine() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		dragGroup(window, "S", "서버");
		String code = awaitCode(window, c -> c.contains("%% @layout S "));
		shown = awaitCanvas(window.tab, shown);
		assertFalse("옮기기만 하면 @style 줄이 생기지 않는다: " + code, code.contains("@style"));
		assertEquals("@layout 줄 말고는 코드 C 그대로", CODE, withoutLayoutLines(code));
		assertFalse(window.canvasOnlyEdits());

		window.color("bg", "#f3dfaf", window.element("서버"));
		code = awaitCode(window, c -> c.contains("%% @style S fill:#f3dfaf"));
		shown = awaitCanvas(window.tab, shown);
		final String styled = code;
		dragGroup(window, "A", "앱");
		code = awaitCode(window, c -> c.contains("%% @layout A "));
		awaitCanvas(window.tab, shown);
		assertEquals("다른 상자를 옮겨도 @style 줄은 하나 그대로: " + code, 1, code.split("@style", -1).length - 1);
		assertTrue(code, code.contains("%% @style S fill:#f3dfaf\n"));
		assertEquals("@layout 줄 말고는 옮기기 전 코드 그대로", withoutLayoutLines(styled), withoutLayoutLines(code));
	}

	/** 묶음(머리 상자·몸통·활성 막대)을 오른쪽으로 40 옮기고 머리 상자에서 마우스를 놓은 것과 같다. */
	private static void dragGroup(final Window window, final String name, final String label) throws Exception {
		onEdt(() -> {
			List<GridElement> group = window.group(name);
			for (GridElement element : group) {
				element.setLocation(element.getRectangle().x + 40, element.getRectangle().y);
			}
			window.handler().getDrawPanel().updatePanelAndScrollbars();
			Component head = (Component) window.element(label + "\n").getComponent();
			MouseEvent event = new MouseEvent(head, MouseEvent.MOUSE_RELEASED, 0, 0, 0, 0, 1, false);
			for (MouseListener listener : head.getMouseListeners()) {
				if (listener instanceof DiagramApplier.MoveListener) {
					listener.mousePressed(event);
					listener.mouseReleased(event);
				}
			}
			return null;
		});
	}

	private static String withoutLayoutLines(String code) {
		return code.replaceAll("(?m)^\\s*%% @layout .*\n", "");
	}

	/** 테스트 8: 번호로 부르는 대상은 앞에 문장을 끼우면 번호가 밀려 다른 요소에 색이 붙는다(한계가 문서대로 동작함을 고정한다). */
	@Test
	public void insertingAStatementBeforeANoteMovesTheColorToTheNewNote() throws Exception {
		final Window window = onEdt(() -> new Window());
		final String styled = withLines(CODE, "%% @style note:6 fill:yellow");
		window.setCode(styled);
		List<String> shown = awaitCanvas(window.tab, null);
		assertTrue(shownWith(shown, "메모").get(0), shownWith(shown, "메모").get(0).contains("bg=yellow"));

		window.setCode(styled.replace("  Note right of S: 메모\n", "  Note left of A: 새 메모\n  Note right of S: 메모\n"));
		shown = awaitCanvas(window.tab, shown);
		List<String> added = shownWith(shown, "새 메모");
		List<String> old = shownWith(shown, "|메모|");
		assertEquals(1, added.size());
		assertTrue("번호 6이 새 메모가 되어 색이 옮겨 간다: " + added, added.get(0).contains("bg=yellow"));
		assertEquals(shown.toString(), 1, old.size());
		assertTrue("옛 메모는 번호가 7로 밀려 기본 색: " + old, old.get(0).contains("bg=#ffffff") && !old.get(0).contains("yellow"));
	}

	/** 색 메뉴로 참여자 묶음을 고르면 머리 상자·몸통·활성 막대가 함께 바뀐다. 각각 자기 대상으로 적는다. */
	@Test
	public void colorOfAWholeParticipantGroupIsWrittenPerElement() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		List<GridElement> group = onEdt(() -> window.group("S"));
		assertEquals("머리 상자, 몸통, 활성 막대", 3, group.size());

		window.color("bg", "#ffddaa", group.toArray(new GridElement[0]));
		String code = awaitCode(window, c -> c.contains("@style activation:1 "));
		shown = awaitCanvas(window.tab, shown);
		assertEquals(withLines(CODE, "%% @style S fill:#ffddaa", "%% @style lifeline:S fill:#ffddaa", "%% @style activation:1 fill:#ffddaa"), code);
		assertEquals("묶음 3개의 색이 모두 바뀌어 그려진다", 3, shownWith(shown, "bg=#ffddaa").size());
		assertFalse(window.canvasOnlyEdits());
	}

	/** 변환기가 정한 색(몸통 회색)을 기본으로 되돌리면 코드에서 뺄 값이 없다: 코드는 그대로이고 캔버스에만 있는 편집으로 남는다. */
	@Test
	public void resettingAConverterDefaultColorStaysACanvasOnlyEdit() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(CODE);
		List<String> shown = awaitCanvas(window.tab, null);
		window.color("bg", null, window.element("bg=#e0e0e0\ngroup=seq-S"));
		Thread.sleep(800);
		assertEquals("코드는 그대로", CODE, window.code());
		assertTrue(window.canvasOnlyEdits());

		// @style 줄로 정한 색이면 되돌릴 때 그 속성을 빼고, 줄이 없어지면 변환기의 기본 색으로 다시 그린다
		final Window second = onEdt(() -> new Window());
		second.setCode(withLines(CODE, "%% @style lifeline:S fill:red"));
		List<String> colored = awaitCanvas(second.tab, null);
		assertTrue(shownWith(colored, "bg=red").size() == 1);
		second.color("bg", null, second.element("bg=red"));
		assertEquals(CODE, awaitCode(second, c -> !c.contains("@style")));
		colored = awaitCanvas(second.tab, colored);
		assertEquals("S의 몸통은 변환기의 기본 색으로 돌아온다", 1, shownWith(colored, "|bg=#e0e0e0|group=seq-S|").size());
		assertFalse(second.canvasOnlyEdits());
	}

	/** 색 이름으로 읽을 수 없는 값(`fill:notacolor`)이 있어도 그림이 그려지고 요소 수가 같다. */
	@Test
	public void aStyleLineWithAnUnreadableColorDoesNotBreakTheDrawing() throws Exception {
		final Window window = onEdt(() -> new Window());
		window.setCode(withLines(CODE, "%% @style S fill:notacolor", "%% @style 없는대상 fill:red", "%% @style note:99 fill:red"));
		List<String> shown = awaitCanvas(window.tab, null);
		assertEquals("요소 수가 @style 줄이 없을 때와 같다", 9, shown.size());
	}

	/**
	 * 오른쪽 단추 메뉴(배경색·글자색)처럼 UMLet 명령으로 바꾼다.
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
					+ "|" + element.getPanelAttributes().replace('\n', '|') + "|," + element.getAdditionalAttributes());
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
