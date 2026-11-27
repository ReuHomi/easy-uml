package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.text.DefaultEditorKit;

import org.junit.Test;

import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.model.ParseResult;

public class CodeEditorPanelTest {

	private static final long WAIT_SECONDS = 5;

	@Test
	public void cmdShortcutsGoToTheCodeAreaNotTheMenu() {
		JTextArea area = new JTextArea();
		int cmd = KeyEvent.META_DOWN_MASK;
		CodeEditorPanel.bindMenuShortcuts(area, cmd);

		InputMap inputMap = area.getInputMap(JComponent.WHEN_FOCUSED);
		assertEquals(DefaultEditorKit.copyAction, inputMap.get(KeyStroke.getKeyStroke(KeyEvent.VK_C, cmd)));
		assertEquals(DefaultEditorKit.pasteAction, inputMap.get(KeyStroke.getKeyStroke(KeyEvent.VK_V, cmd)));
		assertEquals(DefaultEditorKit.cutAction, inputMap.get(KeyStroke.getKeyStroke(KeyEvent.VK_X, cmd)));
		assertEquals(DefaultEditorKit.selectAllAction, inputMap.get(KeyStroke.getKeyStroke(KeyEvent.VK_A, cmd)));
		assertTrue(area.getActionMap().get(DefaultEditorKit.pasteAction) != null);
	}

	private static final String MAC_TEXT = "classDiagram\n  Alpha --> Beta\n  Gamma --> Delta";
	private static final int MAC_START = 13 + 14; // "  Alpha --> Be|ta"
	private static final int CMD = KeyEvent.META_DOWN_MASK;
	private static final int OPT = KeyEvent.ALT_DOWN_MASK;
	private static final int SHIFT = KeyEvent.SHIFT_DOWN_MASK;
	/**
	 * bindMacEditingKeys가 묶는 키마다 한 줄. 키, 수식키, 기대 선택 시작, 기대 선택 끝, 기대 글(null이면 그대로).
	 * 커서는 MAC_START에서 시작한다. 묶는 키를 늘리면 여기에도 한 줄 넣어야 macEditingKeysAreAllTested가 통과한다.
	 * Option+→는 맥(단어 끝)이 아니라 Java nextWord 동작을 기대값으로 고정한다(#75 결정 5: 그대로 둠).
	 */
	private static final Object[][] MAC_KEY_CASES = {
			{ KeyEvent.VK_LEFT, CMD, 13, 13, null },
			{ KeyEvent.VK_RIGHT, CMD, 29, 29, null },
			{ KeyEvent.VK_UP, CMD, 0, 0, null },
			{ KeyEvent.VK_DOWN, CMD, MAC_TEXT.length(), MAC_TEXT.length(), null },
			{ KeyEvent.VK_LEFT, OPT, 25, 25, null },
			{ KeyEvent.VK_RIGHT, OPT, 29, 29, null },
			{ KeyEvent.VK_LEFT, CMD | SHIFT, 13, MAC_START, null },
			{ KeyEvent.VK_RIGHT, CMD | SHIFT, MAC_START, 29, null },
			{ KeyEvent.VK_UP, CMD | SHIFT, 0, MAC_START, null },
			{ KeyEvent.VK_DOWN, CMD | SHIFT, MAC_START, MAC_TEXT.length(), null },
			{ KeyEvent.VK_LEFT, OPT | SHIFT, 25, MAC_START, null },
			{ KeyEvent.VK_RIGHT, OPT | SHIFT, MAC_START, 29, null },
			{ KeyEvent.VK_BACK_SPACE, OPT, 25, 25, "classDiagram\n  Alpha --> ta\n  Gamma --> Delta" },
			{ KeyEvent.VK_DELETE, OPT, MAC_START, MAC_START, "classDiagram\n  Alpha --> Be\n  Gamma --> Delta" },
	};

	/**
	 * 재발 방지(#75 리뷰): 실측표 14개 중 테스트가 11개만 검사했다. 묶은 키 목록과 위 표를 대조해,
	 * 키를 묶고 테스트 줄을 빠뜨리거나 표에만 있고 묶지 않은 키가 있으면 실패한다.
	 */
	@Test
	public void macEditingKeysAreAllTested() {
		JTextArea area = new JTextArea();
		CodeEditorPanel.bindMacEditingKeys(area);
		Set<KeyStroke> bound = new HashSet<KeyStroke>(Arrays.asList(area.getInputMap(JComponent.WHEN_FOCUSED).keys()));
		Set<KeyStroke> tested = new HashSet<KeyStroke>();
		for (Object[] c : MAC_KEY_CASES) {
			tested.add(KeyStroke.getKeyStroke((Integer) c[0], (Integer) c[1]));
		}
		assertEquals("bindMacEditingKeys가 묶은 키와 MAC_KEY_CASES가 다르다", bound, tested);
	}

	/**
	 * 버그 재현: Metal 테마 코드창에 맥 표준 키를 실제 키 이벤트로 보낸다. 바깥 패널은 코드창이 받지 않은 키를
	 * 가져가는 메뉴 역할을 한다. bindMacEditingKeys가 없으면 커서가 그대로이고 키가 바깥으로 새서 실패한다.
	 */
	@Test
	public void macEditingKeysMoveSelectAndDeleteInTheCodeArea() throws Exception {
		final String text = MAC_TEXT;
		final int start = MAC_START;
		Object[][] cases = MAC_KEY_CASES;
		LookAndFeel before = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new MetalLookAndFeel());
		try {
			for (Object[] c : cases) {
				final AtomicInteger leaked = new AtomicInteger();
				final KeyedArea area = new KeyedArea(text);
				JPanel outside = new JPanel();
				outside.add(area);
				KeyStroke stroke = KeyStroke.getKeyStroke((Integer) c[0], (Integer) c[1]);
				outside.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(stroke, "menu");
				outside.getActionMap().put("menu", new AbstractAction() {
					@Override
					public void actionPerformed(ActionEvent e) {
						leaked.incrementAndGet();
					}
				});
				CodeEditorPanel.bindMacEditingKeys(area);
				area.setSize(400, 200); // 줄 처음·끝 이동은 화면 배치가 있어야 줄 경계를 안다
				area.setCaretPosition(start);

				final KeyEvent press = new KeyEvent(area, KeyEvent.KEY_PRESSED, 0L, (Integer) c[1], (Integer) c[0], KeyEvent.CHAR_UNDEFINED);
				SwingUtilities.invokeAndWait(() -> area.press(press)); // 실제 키처럼 EDT에서. EDT 밖 편집은 커서를 옮기지 않는다

				String label = stroke.toString();
				assertEquals(label + " 선택 시작", c[2], area.getSelectionStart());
				assertEquals(label + " 선택 끝", c[3], area.getSelectionEnd());
				assertEquals(label + " 글", c[4] == null ? text : c[4], area.getText());
				assertEquals(label + " 키가 바깥(메뉴)으로 샜다", 0, leaked.get());
			}
		} finally {
			UIManager.setLookAndFeel(before);
		}
	}

	/**
	 * 화면 없는 CI에서는 포커스 관리자가 포커스 없는 컴포넌트의 키를 버린다. 그 다음 단계부터 넣어
	 * 코드창 바인딩 -> 바깥 바인딩 순서의 경쟁을 그대로 거치게 한다.
	 */
	@SuppressWarnings("serial")
	private static final class KeyedArea extends JTextArea {
		KeyedArea(String text) {
			super(text);
		}

		void press(KeyEvent e) {
			processKeyEvent(e);
		}
	}

	@Test
	public void macEditingKeysLeaveCmdBackspaceUnbound() {
		JTextArea area = new JTextArea();
		CodeEditorPanel.bindMacEditingKeys(area);
		InputMap own = area.getInputMap(JComponent.WHEN_FOCUSED);
		assertNull(own.get(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, KeyEvent.META_DOWN_MASK)));
	}

	@Test
	public void cmdOrCtrlZGoesToTheCodeAreaUndo() {
		JTextArea area = new JTextArea();
		int cmd = KeyEvent.META_DOWN_MASK;
		final AtomicInteger undos = new AtomicInteger();
		final AtomicInteger redos = new AtomicInteger();
		CodeEditorPanel.bindUndoShortcuts(area, cmd, undos::incrementAndGet, redos::incrementAndGet);

		InputMap inputMap = area.getInputMap(JComponent.WHEN_FOCUSED);
		Object undoKey = inputMap.get(KeyStroke.getKeyStroke(KeyEvent.VK_Z, cmd));
		assertEquals(CodeEditorPanel.UNDO_ACTION, undoKey);
		assertEquals(CodeEditorPanel.REDO_ACTION, inputMap.get(KeyStroke.getKeyStroke(KeyEvent.VK_Z, cmd | KeyEvent.SHIFT_DOWN_MASK)));
		assertEquals(CodeEditorPanel.REDO_ACTION, inputMap.get(KeyStroke.getKeyStroke(KeyEvent.VK_Y, cmd)));

		area.getActionMap().get(CodeEditorPanel.UNDO_ACTION).actionPerformed(null);
		area.getActionMap().get(CodeEditorPanel.REDO_ACTION).actionPerformed(null);
		assertEquals(1, undos.get());
		assertEquals(1, redos.get());
	}

	@Test
	public void undoesWholeEditsAndForgetsThemOnTabChange() throws Exception {
		final RecordingParser parser = new RecordingParser();
		final Fixture fixture = onEdt(new Callable<Fixture>() {
			@Override
			public Fixture call() {
				return new Fixture(parser);
			}
		});
		try {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.editor.getCodeArea().setText("first source");
					return null;
				}
			});
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					// setText는 지우기+쓰기 두 편집이지만 되돌리기 한 번에 이전 글 전체로 돌아가야 한다
					fixture.editor.getCodeArea().setText("second source");
					return null;
				}
			});
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					assertTrue("편집 메뉴 되돌리기를 켤 수 있어야 한다", fixture.editor.canUndoCode());
					assertTrue(!fixture.editor.canRedoCode());
					fixture.editor.undoCode();
					assertEquals("first source", fixture.editor.getCodeText());
					fixture.editor.undoCode();
					assertEquals("", fixture.editor.getCodeText());
					assertTrue(!fixture.editor.canUndoCode());
					assertTrue(fixture.editor.canRedoCode());
					fixture.editor.undoCode();
					assertEquals("더 되돌릴 것이 없으면 그대로", "", fixture.editor.getCodeText());
					fixture.editor.redoCode();
					assertEquals("first source", fixture.editor.getCodeText());
					fixture.editor.redoCode();
					assertEquals("second source", fixture.editor.getCodeText());

					fixture.tabs.setSelectedComponent(fixture.second);
					fixture.tabs.setSelectedComponent(fixture.first);
					fixture.editor.undoCode();
					assertEquals("탭을 바꾸면 기록을 비운다", "second source", fixture.editor.getCodeText());
					assertTrue(!fixture.editor.canUndoCode());
					return null;
				}
			});
		} finally {
			fixture.close();
		}
	}

	private static final class Fixture {
		final CodeEditorPanel editor;
		final JTabbedPane tabs;
		final JPanel first = new JPanel();
		final JPanel second = new JPanel();

		Fixture(MermaidParser parser) {
			editor = new CodeEditorPanel(parser, 10);
			tabs = new JTabbedPane();
			tabs.addTab("첫 번째", first);
			tabs.addTab("두 번째", second);
			editor.connectTabs(tabs);
		}

		void close() throws Exception {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					editor.close();
					return null;
				}
			});
		}
	}

	private static final class RecordingParser implements MermaidParser {
		final AtomicInteger calls = new AtomicInteger();
		final AtomicBoolean parsedOnEdt = new AtomicBoolean();

		@Override
		public ParseResult parse(String text) {
			calls.incrementAndGet();
			parsedOnEdt.set(SwingUtilities.isEventDispatchThread());
			return ParseResult.failure("parse:" + text);
		}
	}

	private static final class BlockingParser implements MermaidParser {
		final CountDownLatch started = new CountDownLatch(1);
		final CountDownLatch release = new CountDownLatch(1);
		final AtomicBoolean blocked = new AtomicBoolean();

		@Override
		public ParseResult parse(String text) {
			if (!"classDiagram\n".equals(text) && blocked.compareAndSet(false, true)) {
				started.countDown();
				try {
					release.await(WAIT_SECONDS, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
			return ParseResult.failure("parse:" + text);
		}
	}

	@Test
	public void placesEditableCodeBesideExistingCanvas() throws Exception {
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
				JPanel canvas = new JPanel();
				JSplitPane split = CodeEditorPanel.besideCanvas(canvas, 300);
				assertTrue(split.getLeftComponent() instanceof CodeEditorPanel);
				assertSame(canvas, split.getRightComponent());

				CodeEditorPanel editor = (CodeEditorPanel) split.getLeftComponent();
				assertTrue(editor.getCodeArea().isEditable());
				editor.getCodeArea().setText("classDiagram\nA <|-- B");
				assertEquals("classDiagram\nA <|-- B", editor.getCodeText());
				return null;
			}
		});
	}

	@Test
	public void keepsTheEditorAvailableWhenTheParserCannotInitialize() throws Exception {
		final CodeEditorPanel editor = new CodeEditorPanel(null, 10, () -> {
			throw new IllegalStateException("bridge missing");
		});
		final JTabbedPane tabs = new JTabbedPane();
		final JPanel firstDiagram = new JPanel();
		final JPanel secondDiagram = new JPanel();
		onEdt(new Callable<Void>() {
			@Override
			public Void call() {
			tabs.addTab("first", firstDiagram);
			tabs.addTab("second", secondDiagram);
				editor.connectTabs(tabs);
				assertTrue(editor.getCodeArea().isEnabled());
				editor.getCodeArea().setText("classDiagram\nclass Animal");
				assertEquals("classDiagram\nclass Animal", editor.getCodeText());
				assertEquals("파서를 시작하지 못했다: bridge missing", editor.getStatusText());
				tabs.setSelectedComponent(secondDiagram);
				assertEquals("파서를 시작하지 못했다: bridge missing", editor.getStatusText());
				editor.getCodeArea().setText("classDiagram\nclass Plant");
				assertEquals("파서를 시작하지 못했다: bridge missing", editor.getStatusText());
				tabs.setSelectedComponent(firstDiagram);
				assertEquals("classDiagram\nclass Animal", editor.getCodeText());
				assertEquals("파서를 시작하지 못했다: bridge missing", editor.getStatusText());
				return null;
			}
		});
		editor.close();
	}

	@Test
	public void keepsCodeAndStatusSeparateForEachDiagramTab() throws Exception {
		final RecordingParser parser = new RecordingParser();
		final Fixture fixture = onEdt(new Callable<Fixture>() {
			@Override
			public Fixture call() {
				return new Fixture(parser);
			}
		});
		try {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.editor.getCodeArea().setText("first source");
					return null;
				}
			});
			awaitStatus(fixture.editor, "parse:first source");

			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.tabs.setSelectedComponent(fixture.second);
					fixture.editor.getCodeArea().setText("second source");
					return null;
				}
			});
			awaitStatus(fixture.editor, "parse:second source");

			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.tabs.setSelectedComponent(fixture.first);
					assertEquals("first source", fixture.editor.getCodeText());
					assertEquals("parse:first source", fixture.editor.getStatusText());
					return null;
				}
			});
			assertTrue("파싱은 EDT 밖에서 실행되어야 한다", !parser.parsedOnEdt.get());

			onEdt(new Callable<Void>() {
				@Override

				public Void call() {
					fixture.editor.getCodeArea().setText("   ");
					assertEquals(" ", fixture.editor.getStatusText());
					return null;
				}
			});
			assertEquals("공백 입력은 파서를 다시 부르지 않아야 한다", 3, parser.calls.get());
		} finally {
			fixture.close();
		}
	}

	@Test
	public void dropsAnOlderParseWhenTheTextChangesDuringParsing() throws Exception {
		final BlockingParser parser = new BlockingParser();
		final Fixture fixture = onEdt(new Callable<Fixture>() {
			@Override
			public Fixture call() {
				return new Fixture(parser);
			}
		});
		try {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.editor.getCodeArea().setText("old source");
					return null;
				}
			});
			assertTrue("첫 파싱이 시작되지 않았다", parser.started.await(WAIT_SECONDS, TimeUnit.SECONDS));
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.editor.getCodeArea().setText("new source");
					return null;
				}
			});
			parser.release.countDown();
			awaitStatus(fixture.editor, "parse:new source");
		} finally {
			parser.release.countDown();
			fixture.close();
		}
	}

	@Test
	public void routesTheLatestSameTextRequestToTheSelectedTab() throws Exception {
		final BlockingParser parser = new BlockingParser();
		final Fixture fixture = onEdt(new Callable<Fixture>() {
			@Override
			public Fixture call() {
				return new Fixture(parser);
			}
		});
		try {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.editor.getCodeArea().setText("same source");
					return null;
				}
			});
			assertTrue("첫 파싱이 시작되지 않았다", parser.started.await(WAIT_SECONDS, TimeUnit.SECONDS));
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.tabs.setSelectedComponent(fixture.second);
					fixture.editor.getCodeArea().setText("same source");
					return null;
				}
			});
			parser.release.countDown();
			awaitStatus(fixture.editor, "parse:same source");
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					assertSame(fixture.second, fixture.tabs.getSelectedComponent());
					assertEquals("same source", fixture.editor.getCodeText());
					return null;
				}
			});
		} finally {
			parser.release.countDown();
			fixture.close();
		}
	}

	@Test
	public void aNoteStaysWithItsTabUntilCodeIsTyped() throws Exception {
		final RecordingParser parser = new RecordingParser();
		final Fixture fixture = onEdt(new Callable<Fixture>() {
			@Override
			public Fixture call() {
				return new Fixture(parser);
			}
		});
		try {
			onEdt(new Callable<Void>() {
				@Override
				public Void call() {
					fixture.editor.showNote(fixture.second, "note");
					assertEquals("지금 탭이 아니면 상태 줄은 그대로다", " ", fixture.editor.getStatusText());
					fixture.tabs.setSelectedComponent(fixture.second);
					assertEquals("note", fixture.editor.getStatusText());
					assertEquals("", fixture.editor.getCodeText());
					assertTrue("알림만으로는 코드 탭이 되지 않는다", fixture.editor.isBlank(fixture.second));
					assertTrue(!fixture.editor.hasMermaid(fixture.second));
					assertTrue(!fixture.editor.isModified(fixture.second));

					fixture.tabs.setSelectedComponent(fixture.first);
					fixture.editor.showNote(fixture.first, "first note");
					assertEquals("지금 탭이면 바로 보인다", "first note", fixture.editor.getStatusText());
					fixture.tabs.setSelectedComponent(fixture.second);
					assertEquals("note", fixture.editor.getStatusText());
					fixture.editor.getCodeArea().setText("typed");
					return null;
				}
			});
			awaitStatus(fixture.editor, "parse:typed");
		} finally {
			fixture.close();
		}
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
