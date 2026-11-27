package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.baselet.control.config.Config;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.CurrentDiagram;
import com.baselet.diagram.DiagramHandler;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.CurrentGui;
import com.baselet.gui.command.ChangeElementSetting;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.FakeMermaidParser;

/**
 * 이슈 #110 B3: 닫은 다이어그램 탭의 캔버스(DiagramHandler)가 메모리에서 풀려야 한다.
 * 수정 전에는 DiagramApplier의 정적 등록부 값(applier)이 키(handler)를 강하게 잡아 GC 뒤에도 남았다.
 * 탭 하나를 만들고 그리는 일은 helper 메서드 안에서만 하고, 테스트에는 WeakReference만 남긴다.
 */
public class ClosedTabReleaseTest {

	private static final int GC_TRIES = 20;

	private String previousUiManager;
	private BaseGUI previousGui;
	private String code;
	private CodeEditorPanel editor;
	private JTabbedPane tabs;

	@Before
	public void setUp() throws Exception {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
		previousUiManager = Config.getInstance().getUiManager();
		if (previousUiManager == null) {
			Config.getInstance().setUiManager(UIManager.getSystemLookAndFeelClassName());
		}
		// 명령과 속성 창이 부르는 GUI 자리. 호출을 기록하지 않는 빈 GUI라 handler를 잡지 않는다.
		previousGui = CurrentGui.getInstance().getGui();
		CurrentGui.getInstance().setGui(new NoOpGui());
		code = ExampleFiles.load(ExampleFiles.locateDirectory()).get("01-class-basic")[0];
		onEdt(() -> {
			editor = new CodeEditorPanel(FakeMermaidParser.fromRepository(), 10);
			tabs = new JTabbedPane();
			editor.connectTabs(tabs);
			return null;
		});
	}

	@After
	public void tearDown() throws Exception {
		onEdt(() -> {
			if (editor != null) {
				editor.close();
			}
			return null;
		});
		CurrentGui.getInstance().setGui(previousGui);
		Config.getInstance().setUiManager(previousUiManager);
	}

	/** 선택되지 않은 탭을 닫으면(선택 변경 이벤트가 오지 않음) 그 캔버스가 풀리고, 남은 탭은 그대로 동작한다. */
	@Test
	public void closingABackgroundTabReleasesItsCanvasAndKeepsTheOtherTabWorking() throws Exception {
		final JScrollPane keep = addAndDraw();
		final WeakReference<DiagramHandler> closed = drawAnotherThenClose(keep, false);
		assertReleased(closed);

		final DiagramHandler kept = UmletTabs.handlerOf(keep);
		onEdt(() -> {
			assertNotNull("남은 탭의 applier는 RouteMenu가 계속 찾아야 한다", DiagramApplier.of(kept));
			JMenuItem item = RouteMenu.create(kept, Collections.singletonList(kept.getDrawPanel().getGridElements().get(0)));
			assertEquals(RouteMenu.LABEL, item.getText());
			assertFalse("상자만 고르면 꺼진다(applier를 찾았다는 뜻)", item.isEnabled());
			// 색 되쓰기: 오른쪽 단추 메뉴 배경색과 같은 명령. 남은 탭의 command listener가 살아 있어야 코드에 적힌다
			kept.getController().executeCommand(new ChangeElementSetting("bg", "RED",
					Collections.singletonList(kept.getDrawPanel().getGridElements().get(0))));
			return null;
		});
		awaitCode(c -> c.contains("style Animal fill:red"));
	}

	/** 선택된 탭을 닫아 다른 탭으로 선택이 옮겨 가는 경우도 풀린다. */
	@Test
	public void closingTheSelectedTabReleasesItsCanvas() throws Exception {
		final JScrollPane keep = addAndDraw();
		final WeakReference<DiagramHandler> closed = drawAnotherThenClose(keep, true);
		assertReleased(closed);
		assertSame(keep, onEdt(() -> tabs.getSelectedComponent()));
		assertEquals("남은 탭의 코드가 코드창에 돌아온다", code, onEdt(() -> editor.getCodeText()));
	}

	/** 이슈의 재현 순서: 탭을 닫고 편집기를 닫으면 캔버스가 풀린다. */
	@Test
	public void closingTheTabAndTheEditorReleasesTheCanvas() throws Exception {
		final WeakReference<DiagramHandler> ref = drawOnlyTabThenCloseTabAndEditor();
		assertReleased(ref);
	}

	/** dispose는 등록부와 listener에서 빠지고, 두 번 불러도 되며, 같은 handler의 더 새 applier 등록은 건드리지 않는다. */
	@Test
	public void disposeForgetsOnlyItself() throws Exception {
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DiagramApplier first = new DiagramApplier(handler);
			DiagramApplier second = new DiagramApplier(handler);
			assertSame(second, DiagramApplier.of(handler));
			first.dispose();
			assertSame("나중 applier 등록은 그대로", second, DiagramApplier.of(handler));
			second.dispose();
			assertNull(DiagramApplier.of(handler));
			second.dispose();
			assertNull(DiagramApplier.of(handler));
			return null;
		});
	}

	private JScrollPane addAndDraw() throws Exception {
		final JScrollPane tab = onEdt(() -> {
			JScrollPane scroll = DiagramHandler.forExport(null).getDrawPanel().getScrollPane();
			tabs.addTab("diagram", scroll);
			tabs.setSelectedComponent(scroll);
			editor.getCodeArea().setText(code);
			return scroll;
		});
		awaitDrawn(tab);
		return tab;
	}

	/** 강한 참조는 이 메서드 안에서만 가진다. */
	private WeakReference<DiagramHandler> drawAnotherThenClose(final JScrollPane keep, final boolean closeWhileSelected) throws Exception {
		final JScrollPane other = addAndDraw();
		WeakReference<DiagramHandler> ref = new WeakReference<DiagramHandler>(UmletTabs.handlerOf(other));
		onEdt(() -> {
			assertNotNull(DiagramApplier.of(UmletTabs.handlerOf(other)));
			if (!closeWhileSelected) {
				tabs.setSelectedComponent(keep);
			}
			tabs.remove(other);
			showAsCurrent(keep);
			return null;
		});
		return ref;
	}

	private WeakReference<DiagramHandler> drawOnlyTabThenCloseTabAndEditor() throws Exception {
		final JScrollPane only = addAndDraw();
		WeakReference<DiagramHandler> ref = new WeakReference<DiagramHandler>(UmletTabs.handlerOf(only));
		onEdt(() -> {
			tabs.remove(only);
			showAsCurrent(null);
			return null;
		});
		onEdt(() -> {
			editor.close();
			editor = null;
			tabs = null;
			return null;
		});
		return ref;
	}

	/**
	 * 실제 앱에서는 탭을 닫으면 StandaloneGUI가 UMLet의 "지금 다이어그램"(CurrentDiagram)을 남은 탭으로 바꾼다.
	 * 이 테스트에는 그 GUI가 없으므로 같은 일을 한다. 하지 않으면 그 정적 값이 닫은 캔버스를 잡는다(테스트만의 경로).
	 */
	private static void showAsCurrent(JScrollPane tab) {
		CurrentDiagram.getInstance().setCurrentDiagramHandler(tab == null ? null : UmletTabs.handlerOf(tab));
	}

	private static void assertReleased(WeakReference<DiagramHandler> ref) throws Exception {
		for (int i = 0; i < GC_TRIES && ref.get() != null; i++) {
			onEdt(() -> null); // 미뤄 둔 정리(invokeLater)를 끝낸다
			System.gc();
			Thread.sleep(50);
		}
		assertNull("닫은 탭의 DiagramHandler가 GC " + GC_TRIES + "회 뒤에도 남았다", ref.get());
	}

	private static void awaitDrawn(final JScrollPane tab) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (System.nanoTime() < deadline) {
			if (onEdt(() -> !UmletTabs.handlerOf(tab).getDrawPanel().getGridElements().isEmpty())) {
				return;
			}
			Thread.sleep(20);
		}
		throw new AssertionError("캔버스가 그려지지 않았다");
	}

	private void awaitCode(java.util.function.Predicate<String> condition) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		String now = null;
		while (System.nanoTime() < deadline) {
			now = onEdt(() -> editor.getCodeText());
			if (condition.test(now)) {
				return;
			}
			Thread.sleep(20);
		}
		assertTrue("코드가 바뀌지 않았다: " + now, false);
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeLater(future);
		return future.get(10, TimeUnit.SECONDS);
	}
}
