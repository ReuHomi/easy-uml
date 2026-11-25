package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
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

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.baselet.control.basics.geom.DimensionDouble;
import com.baselet.control.config.Config;
import com.baselet.control.constants.Constants;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.interfaces.GridElement;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.CurrentGui;
import com.easyuml.classdiagram.FontTextMeasurer;
import com.easyuml.classdiagram.ScaledTextMeasurer;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.sync.BoxComments;

/**
 * 글자 크기 메뉴 28·32 추가(fix/app/font-size-32)의 검증.
 * 메뉴 값 목록, 클래스 상자·시퀀스 머리 상자가 32에서 글보다 크게 그려지는지, 캔버스에서 32로 바꾼 뒤
 * 코드 기록·저장·다시 열기가 같은지 본다. 앞의 한 건 말고는 진짜 파서가 필요하다. Node나 빌드한 브리지가 없으면
 * CanvasStylesToCodeTest처럼 그 테스트만 건너뛴다.
 */
public class FontSize32Test {

	private static final long WAIT_SECONDS = 20;
	private static final String CLASS_CODE = "classDiagram\n  class Animal {\n    +String name\n    +move() void\n  }\n";
	private static final String CLASS_CODE_32 = CLASS_CODE + "  %% @font Animal 32";
	private static final String SEQUENCE_CODE_32 = "sequenceDiagram\n  participant A as 앱\n  participant S as 서버\n  A->>S: 요청\n  %% @font S 32";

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

	/** 테스트 1: 메뉴 값 목록이 10, 12, 14(기본), 16, 18, 20, 24, 28, 32와 같다. Node가 필요 없다. */
	@Test
	public void menuOffersTheNineSizesUpTo32() throws Exception {
		List<String> labels = onEdt(() -> {
			JMenu menu = FontSizeMenu.create(DiagramHandler.forExport(null), Collections.<GridElement> emptyList());
			List<String> result = new ArrayList<String>();
			for (int i = 0; i < menu.getItemCount(); i++) {
				result.add(menu.getItem(i).getText());
			}
			return result;
		});
		List<Integer> sizes = new ArrayList<Integer>();
		for (String label : labels) {
			sizes.add(Integer.valueOf(label.split(" ")[0]));
		}
		assertEquals(labels.toString(), Arrays.asList(10, 12, 14, 16, 18, 20, 24, 28, 32), sizes);
		assertEquals("기본 표시는 14에만 붙는다", Arrays.asList("10", "12", "14 (기본)", "16", "18", "20", "24", "28", "32"), labels);
		assertEquals("32를 고르면 fontsize=32 줄을 더한다", "제목\nfontsize=32", FontSizeMenu.withFontSize("제목", 32));
		assertEquals("24에서 28·32로 바꾸면 제자리에서 바꾼다", "제목\nfontsize=32\nbg=red", FontSizeMenu.withFontSize("제목\nfontsize=28\nbg=red", 32));
		assertEquals("14는 줄을 지운다(기존 동작)", "제목\nbg=red", FontSizeMenu.withFontSize("제목\nfontsize=32\nbg=red", 14));
	}

	/** 코드 쪽 글자 크기 읽기에는 32를 막는 상한이 없다(조사 항목 b). */
	@Test
	public void commentReaderAccepts28And32() {
		assertEquals(Integer.valueOf(32), BoxComments.readFonts("classDiagram\nclass Animal\n%% @font Animal 32").get("Animal"));
		assertEquals(Integer.valueOf(28), BoxComments.readFonts("classDiagram\nclass Animal\n%% @font Animal 28").get("Animal"));
		String written = BoxComments.writeFont("classDiagram\nclass Animal", "Animal", 32);
		assertEquals("classDiagram\n%% @font Animal 32\nclass Animal", written);
		assertEquals(Integer.valueOf(32), BoxComments.readFonts(written).get("Animal"));
	}

	/** 테스트 2: 클래스 상자는 32(와 28)에서 글보다 크게 그려진다. */
	@Test
	public void classBoxIsLargerThanItsTextAt28And32() throws Exception {
		requireNodeBridge();
		for (int size : new int[] { 28, 32 }) {
			final Window window = onEdt(() -> new Window());
			final String code = CLASS_CODE + "  %% @font Animal " + size;
			onEdt(() -> {
				window.editor.getCodeArea().setText(code);
				return null;
			});
			List<String> shown = awaitCanvas(window.tab, null);
			assertEquals("상자는 Animal 하나: " + shown, 1, shown.size());
			String panel = panelOf(shown.get(0));
			assertTrue("패널 글에 fontsize=" + size + "가 있다: " + panel, Arrays.asList(panel.split("\\|")).contains("fontsize=" + size));
			assertTrue("글이 그대로 있다: " + panel, panel.contains("+String name") && panel.contains("+move() void"));
			int width = Integer.parseInt(part(shown.get(0), 2));
			int height = Integer.parseInt(part(shown.get(0), 3));

			List<String> textLines = textLinesOf(panel);
			// 기대 값 1: FontTextMeasurer(14pt)를 size/14배로 잰 글 너비·높이(ScaledTextMeasurer와 같은 규칙)
			TextMeasurer scaled = ScaledTextMeasurer.of(new FontTextMeasurer(), size);
			double scaledWidth = 0;
			for (String line : textLines) {
				scaledWidth = Math.max(scaledWidth, scaled.width(line));
			}
			double scaledHeight = textLines.size() * scaled.lineHeight();
			assertTrue("너비 " + width + " >= 글 너비 " + scaledWidth, width >= scaledWidth);
			assertTrue("높이 " + height + " >= 글 높이 " + scaledHeight, height >= scaledHeight);

			// 기대 값 2: UMLet이 실제로 size pt 글꼴로 재는 글 크기 + 양쪽 글 둘레 5px(DrawHandler.getDistanceBorderToText)
			DimensionDouble real = umletTextSize(textLines, size);
			assertTrue("너비 " + width + " >= UMLet 글 너비 " + real.getWidth() + " + 10", width >= real.getWidth() + 10);
			assertTrue("높이 " + height + " >= UMLet 글 높이 " + real.getHeight() + " + 10", height >= real.getHeight() + 10);
		}
	}

	/** 테스트 3: 시퀀스 머리 상자는 32에서 글보다 크고, 첫 메시지는 가장 낮은 머리 상자 아래에 온다. */
	@Test
	public void sequenceHeaderIsLargerThanItsTextAndMessageStaysBelowAt32() throws Exception {
		requireNodeBridge();
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(SEQUENCE_CODE_32);
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		String headS = find(shown, e -> panelOf(e).startsWith("서버|") && panelOf(e).contains("group=seq-S") && !panelOf(e).contains("bg="));
		String headA = find(shown, e -> panelOf(e).startsWith("앱|") && panelOf(e).contains("group=seq-A") && !panelOf(e).contains("bg="));
		String message = find(shown, e -> panelOf(e).startsWith("lt=") && panelOf(e).contains("요청"));
		assertTrue("S 머리 상자에 fontsize=32: " + panelOf(headS), Arrays.asList(panelOf(headS).split("\\|")).contains("fontsize=32"));
		assertFalse("A 머리 상자는 기본 크기: " + panelOf(headA), panelOf(headA).contains("fontsize="));

		// design.md 5절: 폭 = 올림20(max(80, 올림10(가장 긴 줄 너비 + 20))), 높이 = max(30, 올림10(줄 수 × 줄 높이 + 10)), 모든 높이는 가장 큰 값 H
		TextMeasurer base = new FontTextMeasurer();
		TextMeasurer at32 = ScaledTextMeasurer.of(base, 32);
		int hS = Math.max(30, up10(1 * at32.lineHeight() + 10));
		int hA = Math.max(30, up10(1 * base.lineHeight() + 10));
		int expectedHeight = Math.max(hS, hA);
		int expectedWidthS = up(Math.max(80, up10(at32.width("서버") + 20)), 20);
		int sx = Integer.parseInt(part(headS, 0));
		int sy = Integer.parseInt(part(headS, 1));
		int sWidth = Integer.parseInt(part(headS, 2));
		int sHeight = Integer.parseInt(part(headS, 3));
		assertEquals("S 머리 상자 폭", expectedWidthS, sWidth);
		assertEquals("S 머리 상자 높이 H", expectedHeight, sHeight);
		assertEquals("A 머리 상자 높이도 같은 H", expectedHeight, Integer.parseInt(part(headA, 3)));
		assertEquals("두 머리 상자의 y가 같다", sy, Integer.parseInt(part(headA, 1)));
		assertTrue("상자 폭 " + sWidth + " >= 글 너비 " + at32.width("서버"), sWidth >= at32.width("서버"));
		assertTrue("상자 높이 " + sHeight + " >= 글 높이 " + at32.lineHeight(), sHeight >= at32.lineHeight());
		DimensionDouble real = umletTextSize(Collections.singletonList("서버"), 32);
		assertTrue("상자 폭 " + sWidth + " >= UMLet 글 너비 " + real.getWidth() + " + 10", sWidth >= real.getWidth() + 10);
		assertTrue("상자 높이 " + sHeight + " >= UMLet 글 높이 " + real.getHeight() + " + 10", sHeight >= real.getHeight() + 10);

		// design.md 7절: B = 머리 상자 아래 끝의 최댓값 = 머리 y + H, 첫 메시지 y = B + 40.
		// 메시지 bounds.y = 메시지 y − 20(6절)이므로 메시지 y = bounds.y + 20.
		int messageY = Integer.parseInt(part(message, 1)) + 20;
		int headerBottom = sy + expectedHeight;
		assertTrue("첫 메시지 y " + messageY + " > 가장 낮은 머리 상자 아래 끝 " + headerBottom, messageY > headerBottom);
		assertEquals("첫 메시지 y == B + 40", headerBottom + 40, messageY);
	}

	/**
	 * 테스트 4: 글자 크기 메뉴의 "32" 항목 → 코드에 `%% @font Animal 32` 한 줄 → .mmd 저장 → 새 창에서 열기 →
	 * fontsize=32와 상자 크기가 같다.
	 */
	@Test
	public void menuItem32GoesIntoTheCodeAndSurvivesSaveAndReopen() throws Exception {
		requireNodeBridge();
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(CLASS_CODE);
			return null;
		});
		List<String> shown = awaitCanvas(window.tab, null);
		assertFalse("처음에는 fontsize가 없다: " + shown.get(0), panelOf(shown.get(0)).contains("fontsize="));
		final int widthBefore = Integer.parseInt(part(shown.get(0), 2));
		final int heightBefore = Integer.parseInt(part(shown.get(0), 3));

		// 오른쪽 클릭 "글자 크기" 메뉴의 32 항목을 누른다
		onEdt(() -> {
			JMenu menu = FontSizeMenu.create(window.handler(), Collections.singletonList(window.element(0)));
			JMenuItem item = null;
			for (int i = 0; i < menu.getItemCount(); i++) {
				if ("32".equals(menu.getItem(i).getText())) {
					item = menu.getItem(i);
				}
			}
			assertNotNull("메뉴에 32 항목이 있다", item);
			BaseGUI previous = CurrentGui.getInstance().getGui();
			CurrentGui.getInstance().setGui(new NoOpGui());
			try {
				item.doClick(0);
			} finally {
				CurrentGui.getInstance().setGui(previous);
			}
			return null;
		});
		String code = awaitCode(window, c -> c.contains("%% @font Animal 32"));
		assertEquals("코드에 한 줄만: " + code, 1, countLines(code, "%% @font Animal 32"));
		shown = awaitCanvas(window.tab, shown);
		assertTrue(shown.get(0), Arrays.asList(panelOf(shown.get(0)).split("\\|")).contains("fontsize=32"));
		final int widthAfter = Integer.parseInt(part(shown.get(0), 2));
		final int heightAfter = Integer.parseInt(part(shown.get(0), 3));
		assertTrue("32로 키우면 상자도 커진다: " + widthBefore + "x" + heightBefore + " → " + widthAfter + "x" + heightAfter,
				widthAfter > widthBefore && heightAfter > heightBefore);
		assertFalse("코드에 적었으므로 캔버스에만 있는 편집이 없다", onEdt(() -> window.editor.hasCanvasOnlyEdits(window.tab)));

		final File file = new File(folder.getRoot(), "font32.mmd");
		final List<String> saved = shown;
		final String savedCode = onEdt(() -> {
			window.dialogs.next = file;
			assertTrue(window.controller.save());
			assertEquals("저장할 때 그림을 바꾸지 않는다", saved, describe(window.tab));
			assertTrue(window.controller.confirmClose(window.tab));
			assertEquals("저장되는 꾸밈은 닫을 때 묻지 않는다", 0, window.dialogs.canvasQuestions);
			return window.code();
		});
		assertEquals(savedCode, MermaidFiles.read(file.toPath()));
		assertEquals("저장한 파일에도 한 줄만", 1, countLines(MermaidFiles.read(file.toPath()), "%% @font Animal 32"));

		final Window second = onEdt(() -> new Window());
		onEdt(() -> {
			assertTrue(second.controller.open(file));
			return null;
		});
		List<String> reopened = awaitCanvas(second.tab, null);
		assertEquals("다시 연 그림 == 저장한 그림", saved, reopened);
		assertTrue(reopened.get(0), Arrays.asList(panelOf(reopened.get(0)).split("\\|")).contains("fontsize=32"));
		assertEquals(widthAfter, Integer.parseInt(part(reopened.get(0), 2)));
		assertEquals(heightAfter, Integer.parseInt(part(reopened.get(0), 3)));
		assertFalse(onEdt(() -> second.editor.hasCanvasOnlyEdits(second.tab)));
	}

	/** 명세 테스트 2의 코드 그대로 다시 열 때도 같은 그림이다(코드에 이미 `%% @font`가 있는 경우). */
	@Test
	public void codeWithFont32DrawsTheSameAfterSaveAndReopen() throws Exception {
		requireNodeBridge();
		final Window window = onEdt(() -> new Window());
		onEdt(() -> {
			window.editor.getCodeArea().setText(CLASS_CODE_32);
			return null;
		});
		final List<String> shown = awaitCanvas(window.tab, null);
		final File file = new File(folder.getRoot(), "font32-code.mmd");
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
		assertEquals(shown, awaitCanvas(second.tab, null));
	}

	private static DimensionDouble umletTextSize(List<String> lines, int fontSize) {
		DiagramHandler handler = DiagramHandler.forExport(null);
		handler.getFontHandler().setFontSize(Double.valueOf(fontSize));
		double width = 0;
		double height = 0;
		for (String line : lines) {
			DimensionDouble size = handler.getFontHandler().getTextSize(line, false);
			width = Math.max(width, size.getWidth());
			height += size.getHeight();
		}
		return new DimensionDouble(width, height);
	}

	/** 패널 글에서 "--"와 설정 줄(bg=, fg=, fontsize=, group=)을 뺀 글 줄. */
	private static List<String> textLinesOf(String panel) {
		List<String> lines = new ArrayList<String>();
		for (String line : panel.split("\\|")) {
			if (!line.equals("--") && !line.startsWith("bg=") && !line.startsWith("fg=") && !line.startsWith("fontsize=") && !line.startsWith("group=")) {
				lines.add(line);
			}
		}
		return lines;
	}

	private static int countLines(String code, String line) {
		int count = 0;
		for (String l : code.split("\n")) {
			if (l.trim().equals(line)) {
				count++;
			}
		}
		return count;
	}

	private static int up10(double value) {
		return (int) Math.ceil(value / 10 - 1e-9) * 10;
	}

	private static int up(int value, int unit) {
		return (value + unit - 1) / unit * unit;
	}

	/** describe()가 만든 "x,y,w,h,패널 글(줄은 |),추가 속성"에서 패널 글. 이 테스트의 글에는 쉼표가 없다. */
	private static String panelOf(String described) {
		return described.split(",")[4];
	}

	private static String part(String described, int index) {
		return described.split(",")[index];
	}

	private static String find(List<String> shown, Predicate<String> condition) {
		for (String element : shown) {
			if (condition.test(element)) {
				return element;
			}
		}
		throw new AssertionError("조건에 맞는 요소가 없다: " + shown);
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

	/** Waits until the canvas shows generated elements different from before; returns "x,y,w,h,text,additional" per element (absolute, 100%). */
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

	private static void requireNodeBridge() {
		Assume.assumeTrue("Node가 없어 건너뛴다", nodeWorks());
		Path bridgeDir = findBridgeDirectory();
		Assume.assumeTrue("mermaid-bridge 폴더를 찾지 못해 건너뛴다", bridgeDir != null);
		Assume.assumeTrue("npm ci를 하지 않아 건너뛴다", Files.isDirectory(bridgeDir.resolve("node_modules")));
		Assume.assumeTrue("npm run build:grammar를 하지 않아 건너뛴다", Files.isRegularFile(bridgeDir.resolve("dist").resolve("classParser.cjs")));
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
