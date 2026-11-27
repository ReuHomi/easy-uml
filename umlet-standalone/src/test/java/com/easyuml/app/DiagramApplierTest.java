package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.MouseListener;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.config.Config;
import com.baselet.control.constants.Constants;
import com.baselet.control.enums.ElementId;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.ElementFactorySwing;
import com.baselet.element.interfaces.GridElement;
import com.easyuml.classdiagram.ClassLayout;
import com.easyuml.classdiagram.ClassDiagramConverter;
import com.easyuml.classdiagram.FontTextMeasurer;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.ModelJson;
import com.easyuml.parser.model.ParseResult;

public class DiagramApplierTest {

	private static final long WAIT_SECONDS = 5;
	private String previousUiManager;

	@Before
	public void initializeUiManager() {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
		previousUiManager = Config.getInstance().getUiManager();
		if (previousUiManager == null) {
			Config.getInstance().setUiManager(UIManager.getSystemLookAndFeelClassName());
		}
	}

	@After
	public void restoreUiManager() {
		Config.getInstance().setUiManager(previousUiManager);
	}

	private static final class SwitchingParser implements MermaidParser {
		private final ParseResult successfulResult;
		final AtomicBoolean parsedOnEdt = new AtomicBoolean();

		SwitchingParser(ParseResult successfulResult) {
			this.successfulResult = successfulResult;
		}

		@Override
		public ParseResult parse(String text) {
			parsedOnEdt.set(SwingUtilities.isEventDispatchThread());
			return text.startsWith("classDiagram") ? successfulResult : ParseResult.failure("invalid source");
		}
	}

	@Test
	public void replacesGeneratedElementsAndPreservesManualElementsAndMovedPositions() throws Exception {
		final ParseResult classResult = example("01-class-basic");
		final ParseResult sequenceResult = example("06-seq-basic");
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
				DiagramHandler handler = DiagramHandler.forExport(null);
				DrawPanel panel = handler.getDrawPanel();
				GridElement manual = ElementFactorySwing.create(ElementId.UMLGeneric,
						new Rectangle(40, 40, 80, 40), "manual element", "", handler);
				panel.addElement(manual);
				manual.updateModelFromText();

				DiagramApplier applier = new DiagramApplier(handler);
				ClassLayout classLayout = ClassDiagramConverter.convert(classResult.getClassModel(), null, null, new FontTextMeasurer());
				int animalIndex = indexOf(classLayout, "class:Animal");
				applier.apply(classResult);
				assertSame(manual, panel.getGridElements().get(0));
				assertEquals(classLayout.getElements().size() + 1, panel.getGridElements().size());

				List<GridElement> firstGenerated = new ArrayList<GridElement>(panel.getGridElements().subList(1, panel.getGridElements().size()));
				GridElement animal = panel.getGridElements().get(animalIndex + 1);
				assertEquals(120, absoluteX(animal, panel, handler));
				assertEquals(80, absoluteY(animal, panel, handler));

				animal.setLocation(animal.getRectangle().x + 30, animal.getRectangle().y + 20);
				panel.updatePanelAndScrollbars();
				int movedX = absoluteX(animal, panel, handler);
				int movedY = absoluteY(animal, panel, handler);
				applier.apply(classResult);
				assertEquals(movedX, absoluteX(panel.getGridElements().get(animalIndex + 1), panel, handler));
				assertEquals(movedY, absoluteY(panel.getGridElements().get(animalIndex + 1), panel, handler));
				assertEquals(classLayout.getElements().size() + 1, panel.getGridElements().size());
				for (GridElement old : firstGenerated) {
					assertFalse(panel.getGridElements().contains(old));
				}

				applier.apply(sequenceResult);
				assertSame(manual, panel.getGridElements().get(0));
				assertTrue(panel.getGridElements().size() > 1);
				return null;
			}
		});
	}

	@Test
	public void reportsOnlyBoxesMovedSinceTheLastApply() throws Exception {
		final ParseResult classResult = example("01-class-basic");
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
				DiagramHandler handler = DiagramHandler.forExport(null);
				DrawPanel panel = handler.getDrawPanel();
				final List<Map<String, Point>> reports = new ArrayList<Map<String, Point>>();
				DiagramApplier applier = new DiagramApplier(handler, moves -> reports.add(new LinkedHashMap<String, Point>(moves)));
				ClassLayout classLayout = ClassDiagramConverter.convert(classResult.getClassModel(), null, null, new FontTextMeasurer());
				applier.apply(classResult);

				applier.reportMoves();
				assertTrue("움직이지 않으면 알리지 않는다", reports.isEmpty());

				GridElement animal = panel.getGridElements().get(indexOf(classLayout, "class:Animal"));
				assertTrue("생성한 상자에 놓기 감지가 붙는다", hasMoveListener(animal));
				animal.setLocation(animal.getRectangle().x + 30, animal.getRectangle().y + 20);
				panel.updatePanelAndScrollbars();
				int movedX = absoluteX(animal, panel, handler);
				int movedY = absoluteY(animal, panel, handler);
				applier.reportMoves();

				assertEquals(1, reports.size());
				assertEquals(1, reports.get(0).size());
				Point reported = reports.get(0).get("Animal");
				assertEquals(movedX, reported.getX());
				assertEquals(movedY, reported.getY());

				applier.reportMoves();
				assertEquals("같은 이동을 두 번 알리지 않는다", 1, reports.size());
				return null;
			}
		});
	}

	/** #109 A10: 빈 곳 끌기(모든 요소를 같은 만큼 옮기는 명령)는 상자 이동이 아니다. 그 뒤 끈 상자만 알린다. */
	@Test
	public void panningTheCanvasIsNotABoxMove() throws Exception {
		final ParseResult classResult = example("01-class-basic");
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
				DiagramHandler handler = DiagramHandler.forExport(null);
				DrawPanel panel = handler.getDrawPanel();
				final List<Map<String, Point>> reports = new ArrayList<Map<String, Point>>();
				DiagramApplier applier = new DiagramApplier(handler, moves -> reports.add(new LinkedHashMap<String, Point>(moves)));
				ClassLayout classLayout = ClassDiagramConverter.convert(classResult.getClassModel(), null, null, new FontTextMeasurer());
				applier.apply(classResult);

				pan(handler, 40, 0);
				pan(handler, 0, 20);
				applier.reportMoves();
				assertTrue("화면 이동은 알리지 않는다: " + reports, reports.isEmpty());

				GridElement animal = panel.getGridElements().get(indexOf(classLayout, "class:Animal"));
				animal.setLocation(animal.getRectangle().x + 30, animal.getRectangle().y + 20);
				applier.reportMoves();
				assertEquals(1, reports.size());
				assertEquals("끈 상자만 알린다: " + reports, java.util.Collections.singleton("Animal"), reports.get(0).keySet());
				assertEquals(absoluteX(animal, panel, handler), reports.get(0).get("Animal").getX());
				assertEquals(absoluteY(animal, panel, handler), reports.get(0).get("Animal").getY());
				return null;
			}
		});
	}

	@Test
	public void onlyAnEqualNonZeroMoveOfEveryBoxIsAWholeShift() {
		Map<String, Point> before = new LinkedHashMap<String, Point>();
		before.put("A", new Point(20, 20));
		before.put("B", new Point(200, 20));
		Map<String, Point> after = new LinkedHashMap<String, Point>();
		after.put("A", new Point(60, 10));
		after.put("B", new Point(240, 10));
		assertEquals(new Point(40, -10).toString(), String.valueOf(DiagramApplier.wholeShift(before, after)));
		after.put("B", new Point(250, 10));
		assertEquals("하나라도 다르게 움직이면 아니다", null, DiagramApplier.wholeShift(before, after));
		assertEquals("움직이지 않았으면 아니다", null, DiagramApplier.wholeShift(before, before));
		after.remove("B");
		assertEquals("상자가 바뀌었으면 아니다", null, DiagramApplier.wholeShift(before, after));
		assertEquals(null, DiagramApplier.wholeShift(new LinkedHashMap<String, Point>(), new LinkedHashMap<String, Point>()));
	}

	@Test
	public void movingABoxWritesALayoutCommentIntoTheCode() throws Exception {
		final ParseResult successfulResult = example("01-class-basic");
		final SwitchingParser parser = new SwitchingParser(successfulResult);
		final DiagramHandler handler = DiagramHandler.forExport(null);
		final DrawPanel panel = handler.getDrawPanel();
		final CodeEditorPanel editor = new CodeEditorPanel(parser, 10);
		final JTabbedPane tabs = new JTabbedPane();
		final JScrollPane scrollPane = panel.getScrollPane();
		final ClassLayout classLayout = ClassDiagramConverter.convert(successfulResult.getClassModel(), null, null, new FontTextMeasurer());
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
				tabs.addTab("diagram", scrollPane);
				editor.connectTabs(tabs);
				editor.getCodeArea().setText("classDiagram\nclass Animal");
				return null;
			}
		});
		try {
			awaitElementCount(panel, classLayout.getElements().size());
			final String expected = onEdt(new Callable<String>() {
				@Override
				public String call() {
					GridElement animal = panel.getGridElements().get(indexOf(classLayout, "class:Animal"));
					animal.setLocation(animal.getRectangle().x + 40, animal.getRectangle().y + 10);
					panel.updatePanelAndScrollbars();
					String line = "%% @layout Animal " + absoluteX(animal, panel, handler) + " " + absoluteY(animal, panel, handler);
					for (MouseListener listener : ((java.awt.Component) animal.getComponent()).getMouseListeners()) {
						if (listener instanceof DiagramApplier.MoveListener) {
							listener.mouseReleased(null);
						}
					}
					return "classDiagram\n" + line + "\nclass Animal";
				}
			});
			awaitCode(editor, expected);
		} finally {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					editor.close();
					return null;
				}
			});
		}
	}

	/** #109 B2: 코드에 적지 못한 이동은 기준 위치를 바꾸지 않아 다음에 다시 적어 보고, 적을 때까지 캔버스 편집으로 센다. */
	@Test
	public void aMoveThatWasNotWrittenIsTriedAgainAndCountsAsACanvasEdit() throws Exception {
		final ParseResult classResult = example("01-class-basic");
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
				DiagramHandler handler = DiagramHandler.forExport(null);
				DrawPanel panel = handler.getDrawPanel();
				final List<Map<String, Point>> reports = new ArrayList<Map<String, Point>>();
				final AtomicBoolean writes = new AtomicBoolean(false);
				DiagramApplier applier = new DiagramApplier(handler, moves -> reports.add(new LinkedHashMap<String, Point>(moves)) && writes.get());
				ClassLayout classLayout = ClassDiagramConverter.convert(classResult.getClassModel(), null, null, new FontTextMeasurer());
				applier.apply(classResult);
				GridElement animal = panel.getGridElements().get(indexOf(classLayout, "class:Animal"));
				animal.setLocation(animal.getRectangle().x + 30, animal.getRectangle().y + 20);

				applier.reportMoves();
				assertEquals(1, reports.size());
				assertTrue("적지 못한 이동은 캔버스 편집이다", applier.hasCanvasOnlyEdits());
				applier.reportMoves();
				assertEquals("다음에 놓을 때 같은 이동을 다시 적어 본다", 2, reports.size());
				assertEquals(reports.get(0), reports.get(1));

				writes.set(true);
				applier.reportMoves();
				assertEquals(3, reports.size());
				assertFalse("적은 뒤에는 캔버스 편집이 아니다", applier.hasCanvasOnlyEdits());
				applier.reportMoves();
				assertEquals("적은 이동은 다시 알리지 않는다", 3, reports.size());
				return null;
			}
		});
	}

	@Test
	public void caretStaysOnTheSameTextAfterACommentIsInserted() {
		String before = "classDiagram\nclass A\n";
		String after = "classDiagram\n%% @layout A 10 20\nclass A\n";
		assertEquals(5, CodeEditorPanel.caretAfterEdit(before, after, 5));
		int inClassLine = before.indexOf("class A") + 2;
		assertEquals(after.indexOf("class A") + 2, CodeEditorPanel.caretAfterEdit(before, after, inClassLine));
		assertEquals(after.length(), CodeEditorPanel.caretAfterEdit(before, after, before.length()));
	}

	/** #109 B6: @layout 좌표를 UMLet이 그릴 격자 칸으로 내린다(음수도 내림). */
	@Test
	public void layoutPositionsAreFlooredToTheGridUmletDrawsOn() {
		Map<String, Point> positions = new LinkedHashMap<String, Point>();
		positions.put("A", new Point(123, 87));
		positions.put("B", new Point(120, 80));
		positions.put("C", new Point(-14, -10));
		Map<String, Point> grid = DiagramApplier.onGrid(positions);
		assertEquals(new Point(120, 80), grid.get("A"));
		assertEquals(new Point(120, 80), grid.get("B"));
		assertEquals(new Point(-20, -10), grid.get("C"));
		assertEquals(positions.keySet(), grid.keySet());
	}

	@Test
	public void keepsTheLastSuccessfulCanvasWhenTheNextParseFails() throws Exception {
		final ParseResult successfulResult = example("01-class-basic");
		final SwitchingParser parser = new SwitchingParser(successfulResult);
		final DiagramHandler handler = DiagramHandler.forExport(null);
		final DrawPanel panel = handler.getDrawPanel();
		final CodeEditorPanel editor = new CodeEditorPanel(parser, 10);
		final JTabbedPane tabs = new JTabbedPane();
		final JScrollPane scrollPane = panel.getScrollPane();
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
				tabs.addTab("diagram", scrollPane);
				editor.connectTabs(tabs);
				editor.getCodeArea().setText("classDiagram\nclass Animal");
				return null;
			}
		});
		try {
			awaitElementCount(panel, 1);
			final List<GridElement> successfulElements = onEdt(new Callable<List<GridElement>>() {
				@Override
				public List<GridElement> call() {
					return new ArrayList<GridElement>(panel.getGridElements());
				}
			});
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					editor.getCodeArea().setText("invalid source");
					return null;
				}
			});
			awaitStatus(editor, "invalid source");
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					assertEquals(successfulElements, panel.getGridElements());
					assertFalse(parser.parsedOnEdt.get());
					return null;
				}
			});
		} finally {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					editor.close();
					return null;
				}
			});
		}
	}

	private static ParseResult example(String name) {
		Map<String, String[]> examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		return ModelJson.parse(examples.get(name)[1]);
	}

	/** 빈 곳을 끈 한 단계와 같다(UniversalListener.dragDiagram: 모든 요소를 옮기는 Move 명령 묶음). 확대 100% px. */
	private static void pan(DiagramHandler handler, int dx, int dy) {
		java.util.Vector<com.baselet.gui.command.Command> moves = new java.util.Vector<com.baselet.gui.command.Command>();
		for (GridElement element : handler.getDrawPanel().getGridElements()) {
			moves.add(new com.baselet.gui.command.Move(java.util.Collections.<com.baselet.control.enums.Direction> emptySet(), element, dx, dy,
					new Point(0, 0), false, false, true, com.baselet.element.sticking.StickableMap.EMPTY_MAP));
		}
		com.baselet.gui.BaseGUI previous = com.baselet.gui.CurrentGui.getInstance().getGui();
		com.baselet.gui.CurrentGui.getInstance().setGui(new NoOpGui());
		try {
			handler.getController().executeCommand(new com.baselet.gui.command.Macro(moves));
		} finally {
			com.baselet.gui.CurrentGui.getInstance().setGui(previous);
		}
	}

	private static int indexOf(ClassLayout layout, String key) {
		for (int i = 0; i < layout.getElements().size(); i++) {
			if (key.equals(layout.getElements().get(i).getKey())) {
				return i;
			}
		}
		throw new AssertionError("요소가 없다: " + key);
	}

	private static boolean hasMoveListener(GridElement element) {
		for (MouseListener listener : ((java.awt.Component) element.getComponent()).getMouseListeners()) {
			if (listener instanceof DiagramApplier.MoveListener) {
				return true;
			}
		}
		return false;
	}

	private static void awaitCode(final CodeEditorPanel editor, final String expected) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
		String actual = null;
		while (System.nanoTime() < deadline) {
			actual = onEdt(new Callable<String>() {
				@Override
				public String call() {
					return editor.getCodeText();
				}
			});
			if (expected.equals(actual)) {
				return;
			}
			Thread.sleep(10);
		}
		throw new AssertionError("코드창에 위치가 적히지 않았다. expected=" + expected + " actual=" + actual);
	}

	private static int absoluteX(GridElement element, DrawPanel panel, DiagramHandler handler) {
		return element.getRectangle().x * Constants.DEFAULTGRIDSIZE / handler.getGridSize()
				+ panel.getOriginAtDefaultZoom().x;
	}

	private static int absoluteY(GridElement element, DrawPanel panel, DiagramHandler handler) {
		return element.getRectangle().y * Constants.DEFAULTGRIDSIZE / handler.getGridSize()
				+ panel.getOriginAtDefaultZoom().y;
	}

	private static void awaitElementCount(final DrawPanel panel, final int minimum) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
		while (System.nanoTime() < deadline) {
			int count = onEdt(new Callable<Integer>() {
				@Override
				public Integer call() {
					return panel.getGridElements().size();
				}
			});
			if (count >= minimum) {
				return;
			}
			Thread.sleep(10);
		}
		throw new AssertionError("캔버스 요소가 생성되지 않았다");
	}

	private static void awaitStatus(final CodeEditorPanel editor, final String expected) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
		while (System.nanoTime() < deadline) {
			String actual = onEdt(new Callable<String>() {
				@Override
				public String call() {
					return editor.getStatusText();
				}
			});
			if (expected.equals(actual)) {
				return;
			}
			Thread.sleep(10);
		}
		throw new AssertionError("상태 줄이 갱신되지 않았다. expected=" + expected);
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeAndWait(future);
		return future.get();
	}
}
