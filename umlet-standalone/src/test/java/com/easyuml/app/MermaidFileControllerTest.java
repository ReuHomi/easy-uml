package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.model.ParseResult;

/** Open, save, export and close flow of MermaidFileController with scripted dialogs and plain tabs. */
public class MermaidFileControllerTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static final String CODE = "classDiagram\n%% @layout Animal 120 80\nclass Animal\n";

	/** Scripted answers; records what the person would have seen. */
	private static final class ScriptedDialogs implements MermaidFileController.Dialogs {
		final Deque<File> files = new ArrayDeque<File>();
		final Deque<Boolean> overwrite = new ArrayDeque<Boolean>();
		final Deque<MermaidFileController.SaveChoice> saveChoices = new ArrayDeque<MermaidFileController.SaveChoice>();
		final Deque<Boolean> discardCanvas = new ArrayDeque<Boolean>();
		final List<String> errors = new ArrayList<String>();
		final List<String> asked = new ArrayList<String>();
		File lastSuggestion;

		@Override
		public File chooseFileToSave(File suggested) {
			asked.add("save");
			lastSuggestion = suggested;
			return files.poll();
		}

		@Override
		public File chooseImageFile(File suggested) {
			asked.add("image");
			lastSuggestion = suggested;
			return files.poll();
		}

		@Override
		public boolean confirmOverwrite(File file) {
			asked.add("overwrite");
			return overwrite.poll();
		}

		@Override
		public MermaidFileController.SaveChoice askSaveChanges(String name) {
			asked.add("ask:" + name);
			return saveChoices.poll();
		}

		@Override
		public boolean confirmDiscardCanvasEdits(String name) {
			asked.add("canvas:" + name);
			return discardCanvas.poll();
		}

		@Override
		public void showError(String message) {
			errors.add(message);
		}

		@Override
		public void showInfo(String message) {}
	}

	/** Plain JTabbedPane tabs; a canvas is "drawn" when the test says so. */
	private static final class FakeTabs implements MermaidFileController.Tabs {
		final JTabbedPane pane;
		final Set<Component> drawn = new HashSet<Component>();
		final List<String> exported = new ArrayList<String>();
		Component lastShown;
		boolean lastModified;
		int created;

		FakeTabs(JTabbedPane pane) {
			this.pane = pane;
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
			JPanel tab = new JPanel();
			pane.addTab("new " + ++created, tab);
			pane.setSelectedComponent(tab);
			return tab;
		}

		@Override
		public void select(Component tab) {
			pane.setSelectedComponent(tab);
		}

		@Override
		public boolean canvasIsEmpty(Component tab) {
			return !drawn.contains(tab);
		}

		@Override
		public void showModified(Component tab, boolean modified) {
			lastShown = tab;
			lastModified = modified;
		}

		@Override
		public void exportImage(Component tab, String format, File file) throws IOException {
			exported.add(format + ":" + file.getName());
			Files.write(file.toPath(), new byte[] { 1 });
		}
	}

	private static final class FailingParser implements MermaidParser {
		@Override
		public ParseResult parse(String text) {
			return ParseResult.failure("not drawn in this test");
		}
	}

	private CodeEditorPanel editor;
	private JTabbedPane pane;
	private JPanel first;
	private FakeTabs tabs;
	private ScriptedDialogs dialogs;
	private MermaidFileController controller;

	@Before
	public void setUp() throws Exception {
		onEdt(() -> {
			editor = new CodeEditorPanel(new FailingParser(), 10);
			pane = new JTabbedPane();
			first = new JPanel();
			pane.addTab("first", first);
			editor.connectTabs(pane);
			tabs = new FakeTabs(pane);
			dialogs = new ScriptedDialogs();
			controller = new MermaidFileController(editor, tabs, dialogs);
			return null;
		});
	}

	@After
	public void tearDown() throws Exception {
		onEdt(() -> {
			editor.close();
			return null;
		});
	}

	@Test
	public void opensIntoTheBlankSelectedTabWithNormalizedText() throws Exception {
		final File file = folder.newFile("animal.mmd");
		Files.write(file.toPath(), CODE.replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8));
		onEdt(() -> {
			assertTrue(controller.open(file));
			assertSame(first, pane.getSelectedComponent());
			assertEquals(CODE, editor.getCodeText());
			assertEquals(CODE, editor.getText(first));
			assertEquals(file.getAbsoluteFile(), editor.getFile(first));
			assertFalse(editor.isModified(first));
			assertSame(first, tabs.lastShown);
			assertFalse(tabs.lastModified);
			assertEquals("animal.mmd", controller.displayName(first, "fallback"));
			assertEquals(0, tabs.created);
			return null;
		});
	}

	@Test
	public void opensIntoANewTabWhenTheSelectedTabIsInUse() throws Exception {
		final File file = write("b.mmd", CODE);
		onEdt(() -> {
			editor.getCodeArea().setText("classDiagram\nclass Typed");
			assertTrue(controller.open(file));
			Component opened = pane.getSelectedComponent();
			assertNotSame(first, opened);
			assertEquals(1, tabs.created);
			assertEquals(CODE, editor.getText(opened));
			assertEquals("classDiagram\nclass Typed", editor.getText(first));
			return null;
		});
	}

	@Test
	public void opensIntoANewTabWhenTheCanvasHasManualElements() throws Exception {
		final File file = write("c.mmd", CODE);
		onEdt(() -> {
			tabs.drawn.add(first);
			assertTrue(controller.open(file));
			assertNotSame(first, pane.getSelectedComponent());
			return null;
		});
	}

	@Test
	public void openingAnOpenFileAgainSelectsItsTab() throws Exception {
		final File file = write("same.mmd", CODE);
		onEdt(() -> {
			assertTrue(controller.open(file));
			tabs.createTab();
			assertTrue(controller.open(new File(file.getParentFile(), "./same.mmd")));
			assertSame(first, pane.getSelectedComponent());
			assertEquals(1, tabs.created);
			return null;
		});
	}

	@Test
	public void aFileThatCannotBeReadChangesNothing() throws Exception {
		final File file = folder.newFile("bad.mmd");
		Files.write(file.toPath(), "class 동물".getBytes("MS949"));
		onEdt(() -> {
			assertFalse(controller.open(file));
			assertEquals(1, dialogs.errors.size());
			assertTrue(dialogs.errors.get(0).startsWith("파일을 열 수 없습니다: bad.mmd"));
			assertEquals("", editor.getCodeText());
			assertNull(editor.getFile(first));
			assertEquals(1, pane.getTabCount());
			return null;
		});
	}

	@Test
	public void typingMarksTheTabModifiedAndSavingAsAddsTheExtension() throws Exception {
		final File chosen = new File(folder.getRoot(), "new picture");
		onEdt(() -> {
			editor.getCodeArea().setText(CODE);
			assertTrue(editor.isModified(first));
			assertSame(first, tabs.lastShown);
			assertTrue(tabs.lastModified);

			dialogs.files.add(chosen);
			assertTrue(controller.save());
			assertEquals(new File("diagram.mmd"), dialogs.lastSuggestion);
			File saved = new File(folder.getRoot(), "new picture.mmd").getAbsoluteFile();
			assertEquals(saved, editor.getFile(first));
			assertEquals(CODE, MermaidFiles.read(saved.toPath()));
			assertFalse(editor.isModified(first));
			assertFalse(tabs.lastModified);
			assertEquals("new picture.mmd", controller.displayName(first, "x"));
			return null;
		});
	}

	@Test
	public void savingAnOpenedFileWritesWithoutAsking() throws Exception {
		final File file = write("keep.mmd", CODE);
		onEdt(() -> {
			assertTrue(controller.open(file));
			editor.getCodeArea().append("class Dog\n");
			assertTrue(editor.isModified(first));
			assertTrue(controller.save());
			assertFalse(dialogs.asked.contains("save"));
			assertEquals(CODE + "class Dog\n", MermaidFiles.read(file.toPath()));
			assertFalse(editor.isModified(first));
			return null;
		});
	}

	@Test
	public void saveAsOverAnotherFileNeedsConfirmation() throws Exception {
		final File file = write("mine.mmd", CODE);
		final File other = write("other.mmd", "classDiagram\nclass Other\n");
		onEdt(() -> {
			assertTrue(controller.open(file));
			dialogs.files.add(other);
			dialogs.overwrite.add(false);
			assertFalse(controller.saveAs());
			assertEquals("classDiagram\nclass Other\n", MermaidFiles.read(other.toPath()));
			assertEquals(file.getAbsoluteFile(), editor.getFile(first));

			dialogs.files.add(other);
			dialogs.overwrite.add(true);
			assertTrue(controller.saveAs());
			assertEquals(CODE, MermaidFiles.read(other.toPath()));
			assertEquals(other.getAbsoluteFile(), editor.getFile(first));
			return null;
		});
	}

	@Test
	public void aFailedWriteKeepsTheTabModified() throws Exception {
		onEdt(() -> {
			editor.getCodeArea().setText(CODE);
			dialogs.files.add(new File(new File(folder.getRoot(), "missing"), "a.mmd"));
			assertFalse(controller.save());
			assertEquals(1, dialogs.errors.size());
			assertTrue(dialogs.errors.get(0).contains("저장할 폴더가 없습니다"));
			assertTrue(editor.isModified(first));
			assertNull(editor.getFile(first));
			return null;
		});
	}

	/** 이슈 #110 A9: 5MB를 넘는 코드는 저장을 거부하고 이유를 보이며, 기존 파일과 코드창 글은 그대로 둔다. */
	@Test
	public void savingCodeLargerThanFiveMegabytesShowsAnErrorAndKeepsEverything() throws Exception {
		final File file = write("large.mmd", CODE);
		char[] filler = new char[(int) MermaidFiles.MAX_BYTES + 1 - CODE.length()];
		java.util.Arrays.fill(filler, 'a');
		final String big = CODE + new String(filler); // UTF-8로 MAX_BYTES + 1바이트
		onEdt(() -> {
			assertTrue(controller.open(file));
			editor.getCodeArea().setText(big);
			assertFalse(controller.save());
			assertEquals(1, dialogs.errors.size());
			assertTrue(dialogs.errors.get(0), dialogs.errors.get(0).startsWith("파일을 저장할 수 없습니다: large.mmd"));
			assertTrue(dialogs.errors.get(0), dialogs.errors.get(0).contains("5MB"));
			assertEquals("기존 파일은 그대로", CODE, MermaidFiles.read(file.toPath()));
			assertEquals("코드창 글은 그대로", big, editor.getCodeText());
			assertTrue("저장하지 못했으니 바뀐 상태", editor.isModified(first));
			assertEquals(file.getAbsoluteFile(), editor.getFile(first));
			assertEquals("임시 파일이 남으면 안 된다", 1, folder.getRoot().list().length);
			return null;
		});
	}

	@Test
	public void savedCodeOpensAgainWithTheSameTextInAFreshWindow() throws Exception {
		final File file = new File(folder.getRoot(), "roundtrip.mmd");
		final String moved = "classDiagram\n%% @layout Animal 300 200\nclass Animal\nAnimal <|-- Dog\n";
		onEdt(() -> {
			editor.getCodeArea().setText(moved);
			dialogs.files.add(file);
			assertTrue(controller.save());

			CodeEditorPanel freshEditor = new CodeEditorPanel(new FailingParser(), 10);
			JTabbedPane freshPane = new JTabbedPane();
			JPanel freshTab = new JPanel();
			freshPane.addTab("fresh", freshTab);
			freshEditor.connectTabs(freshPane);
			try {
				MermaidFileController fresh = new MermaidFileController(freshEditor, new FakeTabs(freshPane), new ScriptedDialogs());
				assertTrue(fresh.open(file));
				assertEquals(moved, freshEditor.getCodeText());
				assertFalse(freshEditor.isModified(freshTab));
			} finally {
				freshEditor.close();
			}
			return null;
		});
	}

	@Test
	public void closingAnUnchangedTabDoesNotAsk() throws Exception {
		final File file = write("quiet.mmd", CODE);
		onEdt(() -> {
			assertTrue(controller.confirmClose(first));
			assertTrue(controller.open(file));
			assertTrue(controller.confirmClose(first));
			assertTrue(dialogs.asked.isEmpty());
			return null;
		});
	}

	@Test
	public void closingAChangedTabAsksAndFollowsTheAnswer() throws Exception {
		final File file = write("ask.mmd", CODE);
		onEdt(() -> {
			assertTrue(controller.open(file));
			editor.getCodeArea().append("class Dog\n");

			dialogs.saveChoices.add(MermaidFileController.SaveChoice.CANCEL);
			assertFalse(controller.confirmClose(first));
			assertEquals("ask:ask.mmd", dialogs.asked.get(0));
			assertEquals(CODE, MermaidFiles.read(file.toPath()));

			dialogs.saveChoices.add(MermaidFileController.SaveChoice.DISCARD);
			assertTrue(controller.confirmClose(first));
			assertFalse(tabs.lastModified);
			assertEquals(CODE, MermaidFiles.read(file.toPath()));

			dialogs.saveChoices.add(MermaidFileController.SaveChoice.SAVE);
			assertTrue(controller.confirmClose(first));
			assertEquals(CODE + "class Dog\n", MermaidFiles.read(file.toPath()));
			return null;
		});
	}

	@Test
	public void closingANewChangedTabStaysOpenWhenSavingIsCancelled() throws Exception {
		onEdt(() -> {
			editor.getCodeArea().setText(CODE);
			dialogs.saveChoices.add(MermaidFileController.SaveChoice.SAVE);
			assertFalse(controller.confirmClose(first));
			assertEquals("새 다이어그램은 파일 이름 없이 묻는다", "ask:null", dialogs.asked.get(0));
			assertEquals("save", dialogs.asked.get(1));
			assertTrue(editor.isModified(first));
			return null;
		});
	}

	@Test
	public void closingTheWindowStopsAtTheFirstCancel() throws Exception {
		onEdt(() -> {
			editor.getCodeArea().setText(CODE);
			Component second = tabs.createTab();
			editor.getCodeArea().setText("classDiagram\nclass Second\n");
			dialogs.saveChoices.add(MermaidFileController.SaveChoice.DISCARD);
			dialogs.saveChoices.add(MermaidFileController.SaveChoice.CANCEL);
			assertFalse(controller.confirmCloseAll());
			assertEquals(2, dialogs.asked.size());
			assertSame(second, pane.getSelectedComponent());
			return null;
		});
	}

	@Test
	public void onlyABlankTabMayBeReusedByUmlet() throws Exception {
		final File file = write("reuse.mmd", CODE);
		onEdt(() -> {
			assertTrue(controller.canReuseTab(first));
			editor.getCodeArea().setText("classDiagram\nclass NotDrawnYet");
			assertFalse("그림 없이 코드만 있는 탭은 UMLet이 바꿔 쓰면 안 된다", controller.canReuseTab(first));
			Component second = tabs.createTab();
			assertTrue(controller.canReuseTab(second));
			assertTrue(controller.open(file));
			assertFalse(controller.canReuseTab(second));
			return null;
		});
	}

	@Test
	public void exportNeedsADrawnCanvas() throws Exception {
		onEdt(() -> {
			assertFalse(controller.exportImage());
			assertEquals(1, dialogs.errors.size());
			assertTrue(dialogs.asked.isEmpty());
			return null;
		});
	}

	@Test
	public void exportUsesTheCodeFileNameAndTheChosenFormat() throws Exception {
		final File file = write("figure.mmd", CODE);
		onEdt(() -> {
			assertTrue(controller.open(file));
			tabs.drawn.add(first);

			dialogs.files.add(new File(folder.getRoot(), "figure"));
			assertTrue(controller.exportImage());
			assertEquals(new File(folder.getRoot(), "figure.png").getAbsoluteFile(), dialogs.lastSuggestion.getAbsoluteFile());
			assertEquals("png:figure.png", tabs.exported.get(0));

			dialogs.files.add(new File(folder.getRoot(), "figure.JPEG"));
			assertTrue(controller.exportImage());
			assertEquals("jpg:figure.JPEG", tabs.exported.get(1));

			dialogs.files.add(new File(folder.getRoot(), "figure.png"));
			dialogs.overwrite.add(false);
			assertFalse(controller.exportImage());
			assertEquals(2, tabs.exported.size());
			return null;
		});
	}

	private File write(String name, String text) throws IOException {
		File file = new File(folder.getRoot(), name);
		MermaidFiles.write(file.toPath(), text);
		return file;
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeLater(future);
		return future.get(10, TimeUnit.SECONDS);
	}
}
