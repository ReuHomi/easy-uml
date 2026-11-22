package com.easyuml.app;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.util.List;

import javax.swing.SwingUtilities;

/**
 * Save, open and export for the Mermaid code of each diagram tab (task C, requirements R16 R17 R18).
 *
 * The saved file is the code text only. Box positions are already in the code as {@code %% @layout}
 * comments (sync), so opening the file and drawing it again restores the same picture.
 * Dialogs and tab handling are behind small interfaces so the flow can be tested without UMLet's window.
 */
public final class MermaidFileController {

	/** Answer to "save changes before closing?". */
	public enum SaveChoice {
		SAVE, DISCARD, CANCEL
	}

	/** Questions and messages shown to the person. Every method is called on the EDT. */
	public interface Dialogs {
		/** Ensures: the chosen file, or null when cancelled. */
		File chooseFileToOpen();

		/** Ensures: the chosen file (extension may be missing), or null when cancelled. */
		File chooseFileToSave(File suggested);

		/** Ensures: the chosen image file (extension may be missing), or null when cancelled. */
		File chooseImageFile(File suggested);

		boolean confirmOverwrite(File file);

		/** name: the .mmd file name, or null for a diagram that was never saved. */
		SaveChoice askSaveChanges(String name);

		/** name: as in askSaveChanges. Ensures: result == the person agreed to close and lose canvas edits that the .mmd file cannot hold. */
		boolean confirmDiscardCanvasEdits(String name);

		void showError(String message);

		void showInfo(String message);
	}

	/** The diagram tabs of the window. Every method is called on the EDT. */
	public interface Tabs {
		/** Ensures: the selected tab, or null when there is none. */
		Component selected();

		/** Ensures: the open tabs in display order. */
		List<Component> all();

		/** Ensures: a new, empty diagram tab that is now in all(). */
		Component createTab();

		void select(Component tab);

		boolean canvasIsEmpty(Component tab);

		/** Effects: sets the tab's "changed" mark and refreshes its title (displayName). */
		void showModified(Component tab, boolean modified);

		/** Effects: writes the tab's whole canvas to file as a format image (ImageExport). */
		void exportImage(Component tab, String format, File file) throws IOException;
	}

	private static final String DEFAULT_NAME = "diagram";

	private final CodeEditorPanel editor;
	private final Tabs tabs;
	private final Dialogs dialogs;

	/**
	 * Requires: EDT && all arguments != null && editor.connectTabs was called with the tabs that tabs describes
	 * Effects: registers itself as the editor's tab state listener.
	 */
	public MermaidFileController(CodeEditorPanel editor, Tabs tabs, Dialogs dialogs) {
		if (editor == null || tabs == null || dialogs == null) {
			throw new IllegalArgumentException("editor, tabs, dialogs가 필요하다");
		}
		this.editor = editor;
		this.tabs = tabs;
		this.dialogs = dialogs;
		editor.setTabStateListener(this::refresh);
	}

	/** Effects: asks for a file and opens it (see open(File)). Ensures: result == a file was opened or selected. */
	public boolean open() {
		requireEdt();
		File file = dialogs.chooseFileToOpen();
		return file != null && open(file);
	}

	/**
	 * Purpose:  .mmd 파일을 연다. 같은 파일이 이미 열려 있으면 그 탭으로 간다.
	 * Requires: EDT && file != null
	 * Ensures:  result == true이면 어떤 탭 t가 선택되고 editor.getFile(t)가 file을 가리키며
	 *           (새로 읽었다면) editor.getText(t) == MermaidFiles.read(file) && !editor.isModified(t).
	 *           선택된 탭이 비어 있으면(코드·파일·캔버스 요소 없음)그 탭을 쓰고, 아니면 새 탭을 만든다.
	 *           result == false이면 탭과 코드는 그대로이고 오류를 보였다.
	 * Effects:  파일을 읽고, 탭을 만들거나 고르고, 코드창 글을 바꾼다(해석과 캔버스 반영이 뒤따른다).
	 */
	public boolean open(File file) {
		requireEdt();
		Component already = tabWithFile(file);
		if (already != null) {
			tabs.select(already);
			return true;
		}
		String text;
		try {
			text = MermaidFiles.read(file.toPath());
		} catch (IOException e) {
			dialogs.showError("파일을 열 수 없습니다: " + file.getName() + "\n" + reason(e));
			return false;
		}
		Component target = tabs.selected();
		if (target == null || !editor.isBlank(target) || !tabs.canvasIsEmpty(target)) {
			target = tabs.createTab();
		}
		tabs.select(target);
		editor.load(target, text, file.getAbsoluteFile());
		dialogs.showInfo("열었습니다: " + file.getAbsolutePath());
		return true;
	}

	/** Ensures: result == the selected tab's code was saved (asks for a file when it has none). */
	public boolean save() {
		requireEdt();
		Component tab = tabs.selected();
		return tab != null && save(tab);
	}

	/** Ensures: result == the selected tab's code was saved to a newly chosen file. */
	public boolean saveAs() {
		requireEdt();
		Component tab = tabs.selected();
		return tab != null && saveAs(tab);
	}

	/**
	 * Requires: EDT && tab은 tabs.all()의 탭
	 * Ensures:  result == true이면 editor.getFile(tab)의 내용 == 저장 시점의 editor.getText(tab) && !editor.isModified(tab)
	 *           파일이 없던 탭이면 saveAs(tab)과 같다. 실패하면 오류를 보이고 false.
	 * Effects:  파일을 쓴다.
	 */
	boolean save(Component tab) {
		File file = editor.getFile(tab);
		return file == null ? saveAs(tab) : write(tab, file);
	}

	/**
	 * Requires: EDT && tab은 tabs.all()의 탭
	 * Ensures:  고른 파일 이름에 ".mmd"를 붙인 f에 대해 result == true이면 f의 내용 == editor.getText(tab) && editor.getFile(tab) == f.
	 *           취소하거나, 다른 기존 파일 덮어쓰기를 거절하거나, 쓰기에 실패하면 false.
	 * Effects:  파일 선택 창을 띄우고 파일을 쓴다.
	 */
	boolean saveAs(Component tab) {
		File current = editor.getFile(tab);
		File chosen = dialogs.chooseFileToSave(current != null ? current : new File(DEFAULT_NAME + "." + MermaidFiles.EXTENSION));
		if (chosen == null) {
			return false;
		}
		File target = MermaidFiles.withExtension(chosen).getAbsoluteFile();
		if (target.exists() && !MermaidFiles.sameFile(target, current) && !dialogs.confirmOverwrite(target)) {
			return false;
		}
		return write(tab, target);
	}

	private boolean write(Component tab, File file) {
		editor.pinBoxPositions(tab); // 다시 열 때 옮기지 않은 상자도 같은 자리에 나오게 한다
		String text = editor.getText(tab);
		try {
			MermaidFiles.write(file.toPath(), text);
		} catch (IOException e) {
			dialogs.showError("파일을 저장할 수 없습니다: " + file.getName() + "\n" + reason(e));
			return false;
		}
		editor.markSaved(tab, file, text);
		dialogs.showInfo("저장했습니다: " + file.getAbsolutePath());
		return true;
	}

	/**
	 * Purpose:  선택된 탭의 그림을 PNG·JPG로 내보낸다(R18). 기본 이름은 .mmd 파일 이름에서 가져온다.
	 * Requires: EDT
	 * Ensures:  result == true이면 고른 파일(확장자가 없으면 ".png")에 캔버스 전체 그림이 그 형식으로 저장됐다.
	 *           캔버스가 비었거나, 취소하거나, 덮어쓰기를 거절하거나, 실패하면 false(취소 말고는 이유를 보인다).
	 * Effects:  파일 선택 창을 띄우고 그림 파일을 쓴다.
	 */
	public boolean exportImage() {
		requireEdt();
		Component tab = tabs.selected();
		if (tab == null || tabs.canvasIsEmpty(tab)) {
			dialogs.showError("내보낼 그림이 없습니다. 먼저 코드를 입력해 그림을 그려 주세요.");
			return false;
		}
		File source = editor.getFile(tab);
		File suggested = source != null
				? MermaidFiles.replaceExtension(source, ImageExport.PNG)
				: new File(DEFAULT_NAME + "." + ImageExport.PNG);
		File chosen = dialogs.chooseImageFile(suggested);
		if (chosen == null) {
			return false;
		}
		File target = ImageExport.withImageExtension(chosen, ImageExport.PNG).getAbsoluteFile();
		if (target.exists() && !dialogs.confirmOverwrite(target)) {
			return false;
		}
		try {
			tabs.exportImage(tab, ImageExport.formatOf(target), target);
		} catch (IOException | RuntimeException e) {
			dialogs.showError("그림을 내보낼 수 없습니다: " + target.getName() + "\n" + reason(e));
			return false;
		}
		dialogs.showInfo("내보냈습니다: " + target.getAbsolutePath());
		return true;
	}

	/**
	 * Purpose:  탭을 닫기 전에 저장하지 않은 코드와 캔버스 편집을 지킨다. 코드를 다룬 탭에서는 UMLet의 ".uxf 저장?" 질문 대신 쓴다.
	 * Requires: EDT && tab != null
	 * Ensures:  코드가 바뀌었으면 먼저 .mmd 저장을 묻는다: 저장 성공·"저장 안 함"이면 계속, 취소·저장 실패면 false.
	 *           코드를 다룬 탭에 .mmd에 담기지 않는 캔버스 편집(editor.hasCanvasOnlyEdits)이 있으면 버려도 되는지 묻고, 아니면 false.
	 *           그 밖에는 true. true이고 코드를 다룬 탭이면 UMLet 변경 표시는 꺼져 있다(UMLet이 다시 묻지 않게).
	 *           코드를 다룬 적 없는 탭은 묻지 않고 true(UMLet이 원래대로 .uxf 저장을 묻는다).
	 * Effects:  탭을 고르고 질문 창을 띄우며, 저장을 고르면 파일을 쓴다.
	 */
	public boolean confirmClose(Component tab) {
		requireEdt();
		if (editor.isModified(tab)) {
			tabs.select(tab);
			SaveChoice choice = dialogs.askSaveChanges(displayName(tab, null));
			if (choice == SaveChoice.SAVE) {
				if (!save(tab)) {
					return false;
				}
			}
			else if (choice != SaveChoice.DISCARD) {
				return false;
			}
		}
		if (editor.hasMermaid(tab) && editor.hasCanvasOnlyEdits(tab)) {
			tabs.select(tab);
			if (!dialogs.confirmDiscardCanvasEdits(displayName(tab, null))) {
				return false;
			}
		}
		if (editor.hasMermaid(tab)) {
			// 코드는 저장했거나 버리기로 했다. UMLet이 같은 탭에 .uxf 저장을 다시 묻지 않게 한다.
			tabs.showModified(tab, false);
		}
		return true;
	}

	/**
	 * Requires: EDT
	 * Ensures:  result == 모든 탭에 대해 confirmClose가 true (첫 false에서 멈춘다)
	 * Effects:  confirmClose와 같다.
	 */
	public boolean confirmCloseAll() {
		requireEdt();
		for (Component tab : tabs.all()) {
			if (!confirmClose(tab)) {
				return false;
			}
		}
		return true;
	}

	/** Ensures: the .mmd file name of tab (e.g. "animal.mmd"), or fallback when the tab has no file. */
	public String displayName(Component tab, String fallback) {
		File file = editor.getFile(tab);
		return file == null ? fallback : file.getName();
	}

	/**
	 * Purpose:  UMLet이 "비어 있는 마지막 탭"을 새 다이어그램이나 .uxf로 바꿔 쓰기 전에, 그 탭의 코드를 지킨다.
	 * Ensures:  result == editor.isBlank(tab) (파일도 코드 글도 없음). 코드만 있고 그림이 없는 탭은 false.
	 * Effects:  없음
	 */
	public boolean canReuseTab(Component tab) {
		return editor.isBlank(tab);
	}

	private void refresh(Component tab) {
		if (editor.hasMermaid(tab) && tabs.all().contains(tab)) {
			tabs.showModified(tab, needsSaving(tab));
		}
	}

	/**
	 * Purpose:  탭 제목의 `*`를 정한다. UMLet은 확대·화면 이동만 해도 "변경됨"으로 표시하므로, 코드를 다룬 탭은 이 값을 쓴다.
	 * Ensures:  코드를 다룬 탭이면 result == (코드가 저장본과 다름 || .mmd에 담기지 않는 캔버스 편집이 있음),
	 *           코드를 다룬 적 없는 탭이면 result == umletChanged(UMLet 원래 표시)
	 * Effects:  캔버스를 읽기만 한다.
	 */
	public boolean needsSaving(Component tab, boolean umletChanged) {
		return editor.hasMermaid(tab) ? needsSaving(tab) : umletChanged;
	}

	private boolean needsSaving(Component tab) {
		return editor.isModified(tab) || editor.hasCanvasOnlyEdits(tab);
	}

	private Component tabWithFile(File file) {
		for (Component tab : tabs.all()) {
			if (MermaidFiles.sameFile(editor.getFile(tab), file)) {
				return tab;
			}
		}
		return null;
	}

	private static String reason(Exception e) {
		return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
	}

	private static void requireEdt() {
		if (!SwingUtilities.isEventDispatchThread()) {
			throw new IllegalStateException("EDT에서만 부를 수 있다");
		}
	}
}
