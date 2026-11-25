package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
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
