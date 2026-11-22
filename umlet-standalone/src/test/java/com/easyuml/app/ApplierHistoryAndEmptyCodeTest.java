package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.config.Config;
import com.baselet.control.enums.ElementId;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.ElementFactorySwing;
import com.baselet.element.interfaces.GridElement;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.CurrentGui;
import com.baselet.gui.command.RemoveElement;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.FakeMermaidParser;
import com.easyuml.parser.ModelJson;
import com.easyuml.parser.model.ParseResult;

/** Review of PR #33, items 4 and 7: undo history across a redraw, and an emptied code area. */
public class ApplierHistoryAndEmptyCodeTest {

	private String previousUiManager;
	private BaseGUI previousGui;

	@Before
	public void initializeUmlet() {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
		previousUiManager = Config.getInstance().getUiManager();
		if (previousUiManager == null) {
			Config.getInstance().setUiManager(UIManager.getSystemLookAndFeelClassName());
		}
		// UMLet's command Controller and property panel go through the GUI; a stand-in answers those calls.
		previousGui = CurrentGui.getInstance().getGui();
		CurrentGui.getInstance().setGui(Mockito.mock(BaseGUI.class, Mockito.RETURNS_DEEP_STUBS));
	}

	@After
	public void restore() throws Exception {
		SwingUtilities.invokeAndWait(() -> {}); // let queued property panel updates finish with the stand-in GUI
		CurrentGui.getInstance().setGui(previousGui);
		Config.getInstance().setUiManager(previousUiManager);
	}

	/** Before the fix, undoing a delete made before a redraw brought the old box back next to the new one. */
	@Test
	public void undoAfterARedrawDoesNotBringBackReplacedElements() throws Exception {
		final ParseResult result = example("01-class-basic");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DrawPanel panel = handler.getDrawPanel();
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(result);
			int drawn = panel.getGridElements().size();

			handler.getController().executeCommand(new RemoveElement(panel.getGridElements().get(0)));
			assertEquals(drawn - 1, panel.getGridElements().size());
			assertTrue(handler.getController().isUndoable());

			applier.apply(result);
			assertEquals(drawn, panel.getGridElements().size());
			assertFalse("다시 그린 뒤에는 이전 요소를 가리키는 기록이 없어야 한다", handler.getController().isUndoable());

			handler.getController().undo();
			assertEquals(drawn, panel.getGridElements().size());
			return null;
		});
	}

	@Test
	public void editsAfterARedrawCanStillBeUndone() throws Exception {
		final ParseResult result = example("01-class-basic");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DrawPanel panel = handler.getDrawPanel();
			new DiagramApplier(handler).apply(result);
			int drawn = panel.getGridElements().size();
			handler.getController().executeCommand(new RemoveElement(panel.getGridElements().get(0)));
			handler.getController().undo();
			assertEquals(drawn, panel.getGridElements().size());
			return null;
		});
	}

	@Test
	public void clearingRemovesGeneratedElementsAndKeepsManualOnes() throws Exception {
		final ParseResult result = example("01-class-basic");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DrawPanel panel = handler.getDrawPanel();
			GridElement manual = ElementFactorySwing.create(ElementId.UMLGeneric, new Rectangle(40, 40, 80, 40), "manual element", "", handler);
			panel.addElement(manual);
			manual.updateModelFromText();
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(result);
			int drawn = panel.getGridElements().size();
			assertTrue(drawn > 1);

			applier.clear();
			assertEquals(1, panel.getGridElements().size());
			assertSame(manual, panel.getGridElements().get(0));
			assertFalse(handler.getController().isUndoable());

			applier.apply(result);
			assertEquals(drawn, panel.getGridElements().size());
			return null;
		});
	}

	@Test
	public void canvasOnlyEditsAreNoticedButRecordedMovesAndZoomAreNot() throws Exception {
		final ParseResult result = example("01-class-basic");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DrawPanel panel = handler.getDrawPanel();
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(result);
			assertFalse(applier.hasCanvasOnlyEdits());

			GridElement box = panel.getGridElements().get(0);
			box.setLocation(box.getRectangle().x + 40, box.getRectangle().y + 20);
			applier.reportMoves(); // 마우스로 옮기면 B가 코드 주석에 적는다
			assertFalse("코드에 적힌 이동은 캔버스 편집이 아니다", applier.hasCanvasOnlyEdits());

			handler.setGridAndZoom(15, false);
			assertFalse("확대만 바꾼 것은 편집이 아니다", applier.hasCanvasOnlyEdits());
			handler.setGridAndZoom(10, false);

			box.setPanelAttributes(box.getPanelAttributes() + "\nbg=red");
			assertTrue("색을 바꾸면 코드에 없는 편집이다", applier.hasCanvasOnlyEdits());
			applier.apply(result);
			assertFalse("다시 그리면 코드대로 돌아간다", applier.hasCanvasOnlyEdits());

			GridElement manual = ElementFactorySwing.create(ElementId.UMLGeneric, new Rectangle(40, 40, 80, 40), "manual element", "", handler);
			panel.addElement(manual);
			manual.updateModelFromText();
			assertTrue("손으로 넣은 요소는 코드에 없다", applier.hasCanvasOnlyEdits());
			applier.apply(result);
			assertTrue(applier.hasCanvasOnlyEdits());
			return null;
		});
	}

	/** PR #43 리뷰 3번: 빈 곳을 끌어 화면을 옮기거나 Ctrl+휠로 확대하면 UMLet이 모든 요소를 같은 만큼 옮긴다. */
	@Test
	public void movingTheWholeDiagramTogetherIsNotAnEdit() throws Exception {
		final ParseResult result = example("02-class-relations");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DrawPanel panel = handler.getDrawPanel();
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(result);
			for (GridElement element : panel.getGridElements()) {
				element.setLocation(element.getRectangle().x - 40, element.getRectangle().y - 40);
			}
			assertFalse("전체가 같이 움직인 것은 화면 이동이다", applier.hasCanvasOnlyEdits());

			GridElement one = panel.getGridElements().get(0);
			one.setLocation(one.getRectangle().x + 10, one.getRectangle().y);
			assertTrue("그중 하나만 더 움직이면 배치가 바뀐 것이다", applier.hasCanvasOnlyEdits());
			return null;
		});
	}

	@Test
	public void deletedGeneratedElementsAreNoticed() throws Exception {
		final ParseResult result = example("01-class-basic");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DrawPanel panel = handler.getDrawPanel();
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(result);
			panel.removeElement(panel.getGridElements().get(0));
			assertTrue("상자 하나를 지운 것은 코드에 없는 편집이다", applier.hasCanvasOnlyEdits());

			applier.apply(result);
			assertFalse(applier.hasCanvasOnlyEdits());
			for (GridElement element : new java.util.ArrayList<GridElement>(panel.getGridElements())) {
				panel.removeElement(element);
			}
			assertTrue("전부 지운 것도 편집이다", applier.hasCanvasOnlyEdits());
			return null;
		});
	}

	@Test
	public void movesThatAreNotWrittenToTheCodeAreNoticed() throws Exception {
		final ParseResult result = example("01-class-basic");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DrawPanel panel = handler.getDrawPanel();
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(result);
			GridElement box = panel.getGridElements().get(0);
			box.setLocation(box.getRectangle().x + 20, box.getRectangle().y);
			assertTrue("방향키 이동처럼 코드에 적히지 않은 상자 이동", applier.hasCanvasOnlyEdits());

			applier.apply(result);
			GridElement relation = panel.getGridElements().get(panel.getGridElements().size() - 1);
			assertTrue("마지막 요소는 관계선이어야 한다: " + relation.getPanelAttributes(), relation.getPanelAttributes().contains("lt="));
			relation.setLocation(relation.getRectangle().x + 20, relation.getRectangle().y + 20);
			assertTrue("선 통째 이동은 코드에 적히지 않는다", applier.hasCanvasOnlyEdits());
			return null;
		});
	}

	@Test
	public void emptyingTheCodeAreaEmptiesTheCanvas() throws Exception {
		final String code = exampleSource("01-class-basic");
		final DiagramHandler handler = DiagramHandler.forExport(null);
		final JScrollPane tab = handler.getDrawPanel().getScrollPane();
		final CodeEditorPanel editor = new CodeEditorPanel(FakeMermaidParser.fromRepository(), 10);
		onEdt(() -> {
			JTabbedPane tabs = new JTabbedPane();
			tabs.addTab("diagram", tab);
			editor.connectTabs(tabs);
			editor.getCodeArea().setText(code);
			return null;
		});
		try {
			awaitElementCount(handler, true);
			onEdt(() -> {
				editor.getCodeArea().setText("  \n");
				return null;
			});
			awaitElementCount(handler, false);

			onEdt(() -> {
				editor.getCodeArea().setText(code);
				return null;
			});
			awaitElementCount(handler, true);

			// 전체 선택 후 붙여 넣기처럼 "지우고 바로 쓰기"는 캔버스를 비우지 않는다.
			onEdt(() -> {
				editor.getCodeArea().selectAll();
				editor.getCodeArea().replaceSelection(code);
				return null;
			});
			Thread.sleep(300);
			assertTrue(onEdt(() -> !handler.getDrawPanel().getGridElements().isEmpty()));
		} finally {
			onEdt(() -> {
				editor.close();
				return null;
			});
		}
	}

	private static void awaitElementCount(DiagramHandler handler, boolean drawn) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (System.nanoTime() < deadline) {
			boolean now = onEdt(() -> !handler.getDrawPanel().getGridElements().isEmpty());
			if (now == drawn) {
				return;
			}
			Thread.sleep(20);
		}
		throw new AssertionError(drawn ? "캔버스가 그려지지 않았다" : "캔버스가 비워지지 않았다");
	}

	private static ParseResult example(String name) {
		return ModelJson.parse(examples().get(name)[1]);
	}

	private static String exampleSource(String name) {
		return examples().get(name)[0];
	}

	private static Map<String, String[]> examples() {
		return ExampleFiles.load(ExampleFiles.locateDirectory());
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeLater(future);
		return future.get(10, TimeUnit.SECONDS);
	}
}
