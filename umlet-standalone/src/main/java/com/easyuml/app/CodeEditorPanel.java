package com.easyuml.app;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.DefaultEditorKit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

import com.baselet.control.HandlerElementMap;
import com.baselet.control.basics.geom.Point;
import com.baselet.control.constants.SystemInfo;
import com.baselet.control.enums.Os;
import com.baselet.diagram.DrawPanel;
import com.baselet.util.logging.Logger;
import com.baselet.util.logging.LoggerFactory;
import com.easyuml.classdiagram.RelationRoute;
import com.easyuml.parser.ErrorText;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.ParseService;
import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.StyleRule;
import com.easyuml.sync.BoxLook;
import com.easyuml.sync.CanvasMoves;
import com.easyuml.sync.CanvasStyles;
import com.easyuml.sync.RouteComments;

public final class CodeEditorPanel extends JPanel implements AutoCloseable {
	private static final Logger log = LoggerFactory.getLogger(CodeEditorPanel.class);

	private final JTextArea codeArea = new JTextArea();
	private final JLabel status = new JLabel(" ");
	private final Map<Component, TabState> states = new IdentityHashMap<Component, TabState>();
	private final MermaidParser testParser;
	private final long quietMillis;
	private final Supplier<ParseService> parseServiceFactory;
	private JTabbedPane diagramTabs;
	private Component activeTab;
	private ParseService parseService;
	private String parseServiceError;
	private boolean loadingTab;
	/** 코드창 되돌리기 기록. 지금 선택된 탭의 편집만 담고, 탭을 바꾸거나 파일을 열면 비운다. */
	private final UndoManager undoHistory = new UndoManager();
	/** 같은 EDT 작업 안에서 생긴 편집 묶음(예: setText의 지우기+쓰기). 작업이 끝나면 undoHistory로 옮긴다. */
	private CompoundEdit pendingEdit;
	private boolean ignoreEdits;
	private boolean closed;
	private Consumer<Component> tabStateListener = tab -> {};

	private static final class TabState {
		String text = "";
		String status = " ";
		String lastParsedText;
		long requestVersion;
		DiagramApplier applier;
		/** applier가 가진 style 문장(drawnStyles)을 해석한 글. 지금 글과 다르면 그 위치로는 style 줄을 고칠 수 없다(#109 B1). */
		String stylesText;
		/** 위치가 맞지 않아 적지 못한 캔버스 꾸밈이 있다. 다음 해석 결과로 적는다(flushPendingStyles). */
		boolean stylesPending;
		/** The .mmd file this tab was opened from or saved to; null for a new, never saved tab. */
		File file;
		/** Text as last opened or saved; the tab is modified while text differs from it. */
		String savedText = "";
	}

	public CodeEditorPanel() {
		this(null, ParseService.DEFAULT_QUIET_MS, null);
	}

	CodeEditorPanel(MermaidParser parser, long quietMillis) {
		this(parser, quietMillis, null);
	}

	CodeEditorPanel(MermaidParser parser, long quietMillis, Supplier<ParseService> parseServiceFactory) {
		super(new BorderLayout(0, 8));
		testParser = parser;
		this.quietMillis = quietMillis;
		this.parseServiceFactory = parseServiceFactory;
		setBorder(new EmptyBorder(10, 10, 10, 10));
		setMinimumSize(new Dimension(220, 0));

		JLabel title = new JLabel("Mermaid 코드");
		codeArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
		codeArea.setTabSize(2);
		codeArea.getAccessibleContext().setAccessibleName("Mermaid 코드 입력");
		bindMenuShortcuts(codeArea, SystemInfo.META_KEY.getMaskDown());
		bindUndoShortcuts(codeArea, SystemInfo.META_KEY.getMaskDown(), this::undoCode, this::redoCode);
		if (SystemInfo.OS == Os.MAC) {
			bindMacEditingKeys(codeArea);
		}

		status.setFont(status.getFont().deriveFont(11f));
		add(title, BorderLayout.NORTH);
		add(new JScrollPane(codeArea), BorderLayout.CENTER);
		add(status, BorderLayout.SOUTH);
		codeArea.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				onTextChanged();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				onTextChanged();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				onTextChanged();
			}
		});
		codeArea.getDocument().addUndoableEditListener(e -> recordEdit(e.getEdit()));
	}

	/**
	 * Purpose:  macOS의 Metal 테마에서 JTextArea 기본 단축키는 Ctrl 조합뿐이라, Cmd+C/V/X/A가
	 *           코드창을 지나 Edit 메뉴(캔버스 복사·붙여 넣기)로 간다. 코드창이 먼저 처리하도록 묶는다.
	 * Requires: area != null && shortcutMask는 KeyEvent의 *_DOWN_MASK 값
	 * Ensures:  area의 WHEN_FOCUSED 입력 맵에서 (C|V|X|A) + shortcutMask가
	 *           각각 DefaultEditorKit의 copy|paste|cut|selectAll 동작을 가리킨다
	 * Effects:  area의 WHEN_FOCUSED 입력 맵을 바꾼다
	 */
	static void bindMenuShortcuts(JTextArea area, int shortcutMask) {
		InputMap inputMap = area.getInputMap(JComponent.WHEN_FOCUSED);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_C, shortcutMask), DefaultEditorKit.copyAction);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_V, shortcutMask), DefaultEditorKit.pasteAction);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_X, shortcutMask), DefaultEditorKit.cutAction);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_A, shortcutMask), DefaultEditorKit.selectAllAction);
	}

	/**
	 * Purpose:  코드창에는 원래 되돌리기가 없어 Cmd/Ctrl+Z가 Edit 메뉴의 캔버스 되돌리기로 갔다.
	 *           코드창에 포커스가 있을 때는 코드창 되돌리기·다시 하기가 먼저 처리되도록 묶는다.
	 * Requires: area != null && undo != null && redo != null && shortcutMask는 KeyEvent의 *_DOWN_MASK 값
	 * Ensures:  area의 WHEN_FOCUSED 입력 맵에서 Z + shortcutMask는 UNDO_ACTION,
	 *           Z + shortcutMask + Shift와 Y + shortcutMask는 REDO_ACTION을 가리키고,
	 *           area의 동작 맵에서 UNDO_ACTION은 undo, REDO_ACTION은 redo를 실행한다
	 * Effects:  area의 WHEN_FOCUSED 입력 맵과 동작 맵을 바꾼다
	 */
	static void bindUndoShortcuts(JTextArea area, int shortcutMask, Runnable undo, Runnable redo) {
		area.getActionMap().put(UNDO_ACTION, new AbstractAction(UNDO_ACTION) {
			@Override
			public void actionPerformed(ActionEvent e) {
				undo.run();
			}
		});
		area.getActionMap().put(REDO_ACTION, new AbstractAction(REDO_ACTION) {
			@Override
			public void actionPerformed(ActionEvent e) {
				redo.run();
			}
		});
		InputMap inputMap = area.getInputMap(JComponent.WHEN_FOCUSED);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, shortcutMask), UNDO_ACTION);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, shortcutMask | KeyEvent.SHIFT_DOWN_MASK), REDO_ACTION);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_Y, shortcutMask), REDO_ACTION);
	}

	/**
	 * Purpose:  Metal 테마는 이동·선택·단어 지우기를 윈도우식(Ctrl+←, Home/End)으로만 묶어서, 맥 표준 키
	 *           (Cmd = 줄·문서 끝까지, Option = 단어 단위, Shift = 선택)를 누르면 코드창이 아무것도 하지 않는다.
	 *           맥 표준대로 묶는다. Ctrl 바인딩을 Cmd로 그대로 복사하면 Cmd+←가 단어 이동이 되므로 복사하지 않는다.
	 * Requires: area != null
	 * Ensures:  area의 WHEN_FOCUSED 입력 맵에서
	 *           Cmd+←/→/↑/↓ -> beginLine/endLine/begin/end 동작,
	 *           Option+←/→ -> previousWord/nextWord 동작,
	 *           위 키에 Shift를 더하면 같은 범위를 선택하는 selection* 동작,
	 *           Option+Backspace/Delete -> deletePrevWord/deleteNextWord 동작을 가리킨다.
	 *           Cmd+Backspace(줄 앞부분 지우기)는 묶지 않는다.
	 * Effects:  area의 WHEN_FOCUSED 입력 맵을 바꾼다
	 */
	static void bindMacEditingKeys(JTextArea area) {
		InputMap inputMap = area.getInputMap(JComponent.WHEN_FOCUSED);
		int cmd = KeyEvent.META_DOWN_MASK;
		int opt = KeyEvent.ALT_DOWN_MASK;
		int shift = KeyEvent.SHIFT_DOWN_MASK;
		Object[][] moves = {
				{ KeyEvent.VK_LEFT, cmd, DefaultEditorKit.beginLineAction, DefaultEditorKit.selectionBeginLineAction },
				{ KeyEvent.VK_RIGHT, cmd, DefaultEditorKit.endLineAction, DefaultEditorKit.selectionEndLineAction },
				{ KeyEvent.VK_UP, cmd, DefaultEditorKit.beginAction, DefaultEditorKit.selectionBeginAction },
				{ KeyEvent.VK_DOWN, cmd, DefaultEditorKit.endAction, DefaultEditorKit.selectionEndAction },
				{ KeyEvent.VK_LEFT, opt, DefaultEditorKit.previousWordAction, DefaultEditorKit.selectionPreviousWordAction },
				{ KeyEvent.VK_RIGHT, opt, DefaultEditorKit.nextWordAction, DefaultEditorKit.selectionNextWordAction },
		};
		for (Object[] move : moves) {
			int key = (Integer) move[0];
			int mask = (Integer) move[1];
			inputMap.put(KeyStroke.getKeyStroke(key, mask), move[2]);
			inputMap.put(KeyStroke.getKeyStroke(key, mask | shift), move[3]);
		}
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, opt), DefaultEditorKit.deletePrevWordAction);
		inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, opt), DefaultEditorKit.deleteNextWordAction);
	}

	static final String UNDO_ACTION = "easyuml-code-undo";
	static final String REDO_ACTION = "easyuml-code-redo";

	/**
	 * Purpose:  한 번의 키 입력·붙여 넣기·캔버스에서 온 코드 갱신은 문서 편집 여러 개(지우기+쓰기)로 온다.
	 *           같은 EDT 작업 안의 편집을 하나로 묶어, 되돌리기 한 번에 중간의 빈 글이 보이지 않게 한다.
	 * Requires: 없음 (EDT 밖에서 불려도 된다)
	 * Ensures:  EDT 밖이거나 ignoreEdits이거나 closed이면 기록하지 않는다. 아니면 edit은 pendingEdit에 들어가고,
	 *           지금 EDT 작업이 끝난 뒤 pendingEdit 전체가 undoHistory의 편집 하나가 된다.
	 * Effects:  pendingEdit을 바꾸고, 새 묶음을 시작할 때 flushPendingEdit을 EDT에 예약한다.
	 *           EDT 밖의 편집을 기록하면 EDT의 flushPendingEdit과 경쟁해 NPE가 날 수 있으므로 건너뛴다.
	 */
	private void recordEdit(UndoableEdit edit) {
		if (ignoreEdits || closed || !SwingUtilities.isEventDispatchThread()) {
			return;
		}
		CompoundEdit group = pendingEdit;
		if (group == null) {
			group = new CompoundEdit();
			pendingEdit = group;
			SwingUtilities.invokeLater(this::flushPendingEdit);
		}
		group.addEdit(edit);
	}

	private void flushPendingEdit() {
		if (pendingEdit == null) {
			return;
		}
		CompoundEdit group = pendingEdit;
		pendingEdit = null;
		group.end();
		undoHistory.addEdit(group);
	}

	private void forgetUndoHistory() {
		pendingEdit = null;
		undoHistory.discardAllEdits();
	}

	/**
	 * Requires: EDT
	 * Ensures:  result == (아직 기록에 옮기지 않은 편집 묶음이 있음 || 되돌릴 편집이 있음). 닫힌 뒤에는 false.
	 * Effects:  없음
	 */
	public boolean canUndoCode() {
		return !closed && (pendingEdit != null || undoHistory.canUndo());
	}

	/**
	 * Requires: EDT
	 * Ensures:  result == (새 편집 묶음이 없음 && 다시 할 편집이 있음). 닫힌 뒤에는 false.
	 * Effects:  없음
	 */
	public boolean canRedoCode() {
		return !closed && pendingEdit == null && undoHistory.canRedo();
	}

	/**
	 * Requires: EDT
	 * Ensures:  되돌릴 편집이 있으면 코드 글이 마지막 편집 묶음 이전 글이 된다. 없으면 아무것도 바꾸지 않는다.
	 * Effects:  코드 글을 바꾼다. 그 뒤 보통의 해석·다시 그리기가 일어난다.
	 */
	public void undoCode() {
		flushPendingEdit();
		if (closed || !undoHistory.canUndo()) {
			return;
		}
		try {
			undoHistory.undo();
		} catch (CannotUndoException e) {
			log.warn("코드창 되돌리기에 실패해 기록을 비웁니다", e);
			forgetUndoHistory();
		}
	}

	/**
	 * Requires: EDT
	 * Ensures:  다시 할 편집이 있으면 마지막으로 되돌린 편집 묶음을 다시 적용한다. 없으면 아무것도 바꾸지 않는다.
	 * Effects:  코드 글을 바꾼다. 그 뒤 보통의 해석·다시 그리기가 일어난다.
	 */
	public void redoCode() {
		flushPendingEdit();
		if (closed || !undoHistory.canRedo()) {
			return;
		}
		try {
			undoHistory.redo();
		} catch (CannotRedoException e) {
			log.warn("코드창 다시 하기에 실패해 기록을 비웁니다", e);
			forgetUndoHistory();
		}
	}

	/**
	 * Requires: EDT && tabs != null; call once after the tabbed canvas has been constructed.
	 * Ensures: each diagram tab owns its own source text and generated diagram state;
	 *          edits are submitted through ParseService and callbacks are delivered on EDT when parser initialization succeeds;
	 *          otherwise the editor remains available and shows the initialization error.
	 * Effects: registers a tab listener, creates and warms a background parser when available.
	 * Contract: docs/contracts/parser-invocation.md
	 */
	public void connectTabs(JTabbedPane tabs) {
		if (!SwingUtilities.isEventDispatchThread() || tabs == null || diagramTabs != null) {
			throw new IllegalStateException("탭 연결은 EDT에서 한 번만 가능하다");
		}
		diagramTabs = tabs;
		tabs.addChangeListener(event -> onTabChanged());
		// 탭을 닫으면 그 캔버스를 메모리에서 풀리게 한다(#110 B3). 선택되지 않은 탭을 닫으면 선택이 그대로라
		// 위 감지가 오지 않으므로 여기서도 본다. 같은 작업 안에서 다시 넣는 경우를 위해 한 차례 미룬다.
		tabs.addContainerListener(new ContainerAdapter() {
			@Override
			public void componentRemoved(ContainerEvent event) {
				Component removed = event.getChild();
				SwingUtilities.invokeLater(() -> onTabRemoved(removed));
			}
		});
		try {
			if (testParser != null) {
				parseService = new ParseService(testParser, quietMillis, SwingUtilities::invokeLater, (text, result) -> {});
			} else if (parseServiceFactory != null) {
				parseService = parseServiceFactory.get();
			} else {
				parseService = ParseService.forRepository(SwingUtilities::invokeLater, (text, result) -> {});
			}
			if (parseService == null) {
				throw new IllegalStateException("ParseService가 생성되지 않았다");
			}
			parseService.warmUp();
		} catch (RuntimeException e) {
			if (parseService != null) {
				parseService.close();
				parseService = null;
			}
			parseServiceError = "파서를 시작하지 못했다: " + e.getMessage();
		}
		onTabChanged();
	}

	private void onTabChanged() {
		forgetClosedTabs();

		Component selected = diagramTabs.getSelectedComponent();
		if (activeTab == selected) {
			return;
		}
		activeTab = selected;
		TabState current = selected == null ? null : stateFor(selected);
		if (current != null && parseServiceError != null) {
			current.status = parseServiceError;
		}
		loadingTab = true;
		ignoreEdits = true;
		try {
			codeArea.setText(current == null ? "" : current.text);
			status.setText(current == null ? " " : current.status);
			codeArea.setEnabled(current != null);
		} finally {
			loadingTab = false;
			ignoreEdits = false;
		}
		forgetUndoHistory(); // 기록은 이전 탭 글의 위치를 가리키므로 새 탭에서는 쓸 수 없다
		if (parseService != null && current != null && !current.text.trim().isEmpty()
				&& (!current.text.equals(current.lastParsedText) || current.stylesPending)) {
			submitParse(selected, current);
		}
	}

	/**
	 * Purpose:  탭 묶음에서 빠진 탭의 상태를 지우고 그 applier를 dispose한다. 남겨 두면 닫은 캔버스가 메모리에 남는다(#110 B3).
	 * Requires: EDT && connectTabs 이후
	 * Ensures:  states의 키 ⊆ 지금 diagramTabs에 있는 탭 && 지운 상태의 applier는 dispose됨
	 * Effects:  states를 바꾼다. 닫힌 뒤(closed)에는 아무것도 하지 않는다.
	 *           activeTab은 바꾸지 않는다(선택 변경 처리 onTabChanged가 맡는다).
	 */
	private void forgetClosedTabs() {
		if (closed) {
			return;
		}
		Set<Component> openTabs = Collections.newSetFromMap(new IdentityHashMap<Component, Boolean>());
		for (int i = 0; i < diagramTabs.getTabCount(); i++) {
			openTabs.add(diagramTabs.getComponentAt(i));
		}
		for (Iterator<Map.Entry<Component, TabState>> it = states.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Component, TabState> entry = it.next();
			if (!openTabs.contains(entry.getKey())) {
				dispose(entry.getValue());
				it.remove();
			}
		}
	}

	/**
	 * Purpose:  닫은 탭의 캔버스를 잡고 있는 것을 놓는다. 우리 상태·applier 등록(forgetClosedTabs)과
	 *           UMLet의 요소 → 캔버스 정적 맵(HandlerElementMap)이다. 둘 중 하나라도 남으면 캔버스 전체가 메모리에 남는다.
	 * Requires: EDT && removed는 diagramTabs에서 빠진 component
	 * Ensures:  removed가 지금 diagramTabs에 없고 캔버스 탭이면 HandlerElementMap에 그 캔버스의 요소가 없다.
	 *           다시 들어와 있으면 아무것도 하지 않는다.
	 * Effects:  states, APPLIERS, HandlerElementMap을 바꾼다. 편집기를 닫은 뒤에도 탭이 닫히면 맵을 정리한다.
	 */
	private void onTabRemoved(Component removed) {
		if (diagramTabs.indexOfComponent(removed) >= 0) {
			return;
		}
		forgetClosedTabs();
		if (removed instanceof JScrollPane && ((JScrollPane) removed).getViewport().getView() instanceof DrawPanel) {
			HandlerElementMap.removeHandler(UmletTabs.handlerOf(removed));
		}
	}

	private TabState stateFor(Component tab) {
		TabState state = states.get(tab);
		if (state == null) {
			state = new TabState();
			states.put(tab, state);
		}
		return state;
	}

	private void onTextChanged() {
		if (loadingTab || closed || activeTab == null) {
			return;
		}
		Component tab = activeTab;
		TabState state = stateFor(tab);
		state.text = codeArea.getText();
		state.requestVersion++;
		if (parseService == null) {
			state.status = parseServiceError == null ? "파서를 사용할 수 없다" : parseServiceError;
			status.setText(state.status);
		}
		else {
			state.status = " ";
			status.setText(state.status);
			if (!state.text.trim().isEmpty()) {
				submitParse(tab, state);
			}
			else if (state.applier != null) {
				// 전체 선택 후 붙여 넣기는 "지우기 → 쓰기" 두 번의 변경으로 온다. 같은 EDT 작업이 끝난 뒤에도 비어 있을 때만 비운다.
				long version = state.requestVersion;
				SwingUtilities.invokeLater(() -> clearIfStillEmpty(tab, state, version));
			}
		}
		tabStateListener.accept(tab);
	}

	/**
	 * Purpose: 코드창을 비우면 캔버스의 생성 요소도 비운다(PR #33 리뷰 7번). 손으로 넣은 요소는 남는다.
	 * Requires: EDT
	 * Ensures: 그 사이 탭의 글이 바뀌지 않았고(requestVersion == version) 여전히 공백뿐이면 state.applier.clear()를 부른다.
	 * Effects: 캔버스를 바꾸고 상태 듣는 쪽을 부른다.
	 */
	private void clearIfStillEmpty(Component tab, TabState state, long version) {
		if (closed || state.requestVersion != version || !state.text.trim().isEmpty() || state.applier == null) {
			return;
		}
		state.applier.clear();
		state.stylesPending = false;
		state.lastParsedText = state.text;
		tabStateListener.accept(tab);
	}

	private void submitParse(Component tab, TabState state) {
		final long version = ++state.requestVersion;
		parseService.submit(state.text, (text, result) -> onParseResult(tab, version, text, result));
	}

	private void onParseResult(Component tab, long version, String text, ParseResult result) {
		if (closed || activeTab != tab || diagramTabs.getSelectedComponent() != tab
				|| !text.equals(codeArea.getText()) || !states.containsKey(tab)) {
			return;
		}
		TabState state = states.get(tab);
		if (state.requestVersion != version || !text.equals(state.text)) {
			return;
		}
		if (result.isOk()) {
			try {
				if (state.applier == null) {
					JScrollPane scroll = (JScrollPane) tab;
					DrawPanel panel = (DrawPanel) scroll.getViewport().getView();
					state.applier = new DiagramApplier(panel.getHandler(), moves -> onBoxesMoved(tab, moves),
							(edits, styles) -> onBoxesRestyled(tab, edits, styles), routes -> onRoutesChanged(tab, routes));
				}
				if (state.stylesPending && flushPendingStyles(tab, state, text, result)) {
					return;
				}
				state.applier.apply(result);
				state.stylesText = text;
				state.status = " ";
				state.lastParsedText = text;
				tabStateListener.accept(tab);
			} catch (RuntimeException e) {
				state.status = "캔버스 반영 실패: " + e.getMessage();
			}
		}
		else {
			ParseError error = result.getErrors().get(0);
			state.status = ErrorText.forUser(error, text);
			state.lastParsedText = text;
		}
		status.setText(state.status);
	}

	/**
	 * Purpose: writes boxes moved on the canvas back into the code as layout comments.
	 * Requires: EDT; moves maps model names to box top-left at 100% zoom, absolute (layout-comment.md 2).
	 * Ensures: when tab is the active tab, the code text becomes CanvasMoves.writeAll(previous text, moves)
	 *          and the caret stays on the same text, and result == true; otherwise nothing changes and result == false.
	 *          If writing fails the code is unchanged, the status line shows the reason and result == false.
	 * Effects: replaces the code text, which triggers the usual parse and canvas update.
	 * Contract: docs/contracts/layout-comment.md
	 */
	boolean onBoxesMoved(Component tab, Map<String, Point> moves) {
		if (closed || activeTab != tab || !states.containsKey(tab)) {
			return false;
		}
		String before = codeArea.getText();
		String after;
		try {
			after = CanvasMoves.writeAll(before, moves);
		} catch (RuntimeException e) {
			states.get(tab).status = "옮긴 위치를 코드에 적지 못했다: " + e.getMessage();
			status.setText(states.get(tab).status);
			return false;
		}
		if (after.equals(before)) {
			return true;
		}
		int caret = codeArea.getCaretPosition();
		codeArea.setText(after);
		codeArea.setCaretPosition(caretAfterEdit(before, after, caret));
		return true;
	}

	/**
	 * Purpose: 캔버스에서 바꾼 상자 크기·클래스 색·글자 크기를 코드에 적는다(%% @size, style, %% @font).
	 * Requires: EDT; edits는 DiagramApplier.reportStyles가 고른 바뀐 꾸밈, styles는 마지막으로 그린 코드의 색 문장.
	 * Ensures: tab이 지금 탭이면 코드 글 == CanvasStyles.write(이전 글, styles, edits).getSource(), 커서는 같은 글 위.
	 *          result == 코드에 적지 못한 꾸밈. tab이 지금 탭이 아니거나 쓰다 실패하면 모든 꾸밈(실패하면 상태 줄에 이유).
	 * Effects: 코드 글을 바꾼다. 그 뒤 보통의 해석·다시 그리기가 일어난다(onBoxesMoved와 같다).
	 * Contract: docs/contracts/layout-comment.md
	 */
	Map<String, Set<BoxLook.Aspect>> onBoxesRestyled(Component tab, CanvasStyles.Edits edits, List<StyleRule> styles) {
		if (closed || activeTab != tab || !states.containsKey(tab)) {
			return edits.aspects();
		}
		TabState state = states.get(tab);
		String before = codeArea.getText();
		if (stylesAreStale(state, before) && hasColor(edits)) {
			// 저장이 넣은 주석 줄이나 아직 해석하지 않은 앞 편집 때문에 style 문장 위치가 지금 글과 다르다(#109 B1).
			// 지금 글을 다시 해석해 위치를 받은 뒤 적는다(flushPendingStyles). 그때까지는 캔버스에만 있는 편집이다.
			state.stylesPending = true;
			submitParse(tab, state);
			return edits.aspects();
		}
		CanvasStyles.Result written;
		try {
			written = CanvasStyles.write(before, styles, edits);
		} catch (RuntimeException e) {
			states.get(tab).status = "바꾼 크기·색·글자 크기를 코드에 적지 못했다: " + e.getMessage();
			status.setText(states.get(tab).status);
			return edits.aspects();
		}
		String after = written.getSource();
		if (!after.equals(before)) {
			int caret = codeArea.getCaretPosition();
			codeArea.setText(after);
			codeArea.setCaretPosition(caretAfterEdit(before, after, caret));
		}
		return written.getMissed();
	}

	/**
	 * Purpose:  #109 B1. style 문장 위치가 맞지 않아 미뤄 둔 캔버스 꾸밈을, 지금 글을 새로 해석한 위치로 적는다.
	 * Requires: EDT && state.stylesPending && result.isOk() && text == state.text == 코드창 글 && state.applier != null
	 * Ensures:  !state.stylesPending. 결과가 클래스이고 마지막으로 그린 것도 클래스이면
	 *           state.applier.drawnStyles() == 결과의 styles && state.stylesText == text이고, reportStyles로 아직 적지 않은 꾸밈을 적는다.
	 *           result == (코드 글이 바뀌었음(바뀐 글을 다시 해석해 그린다) || text == state.lastParsedText(이미 그린 글이라 다시 그리지 않는다))
	 * Effects:  코드 글을 바꿀 수 있다(그러면 onTextChanged가 해석을 다시 요청한다).
	 */
	private boolean flushPendingStyles(Component tab, TabState state, String text, ParseResult result) {
		state.stylesPending = false;
		if (result.getClassModel() == null || state.applier.drawsSequence()) {
			return false;
		}
		state.applier.useStyles(result.getClassModel().getStyles());
		state.stylesText = text;
		state.applier.reportStyles();
		return !codeArea.getText().equals(text) || text.equals(state.lastParsedText);
	}

	/** Ensures: result == 클래스를 그렸고, 그 style 문장을 해석한 글(stylesText)이 글 text와 다르다. */
	private static boolean stylesAreStale(TabState state, String text) {
		return state.applier != null && !state.applier.drawsSequence() && state.stylesText != null && !state.stylesText.equals(text);
	}

	private static boolean hasColor(CanvasStyles.Edits edits) {
		for (Set<BoxLook.Aspect> aspects : edits.aspects().values()) {
			if (aspects.contains(BoxLook.Aspect.BACKGROUND) || aspects.contains(BoxLook.Aspect.FOREGROUND)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Purpose: 캔버스에서 바꾼 연결선 경로를 코드의 %% @route 줄에 적거나 지운다(#45 2단계).
	 * Requires: EDT; edits의 키는 RelationIds 형식, 값 null은 자동 경로로 되돌림.
	 * Ensures: tab이 지금 탭이면 코드 글 == RouteComments.writeAll(이전 글, edits), 커서는 같은 글 위, result == true.
	 *          tab이 지금 탭이 아니거나 쓰다 실패하면 글을 바꾸지 않고 result == false(실패하면 상태 줄에 이유).
	 * Effects: 코드 글을 바꾼다. 그 뒤 보통의 해석·다시 그리기가 일어난다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	boolean onRoutesChanged(Component tab, Map<String, RelationRoute> edits) {
		if (closed || activeTab != tab || !states.containsKey(tab)) {
			return false;
		}
		String before = codeArea.getText();
		String after;
		try {
			after = RouteComments.writeAll(before, edits);
		} catch (RuntimeException e) {
			states.get(tab).status = "바꾼 선 경로를 코드에 적지 못했다: " + e.getMessage();
			status.setText(states.get(tab).status);
			return false;
		}
		if (!after.equals(before)) {
			int caret = codeArea.getCaretPosition();
			codeArea.setText(after);
			codeArea.setCaretPosition(caretAfterEdit(before, after, caret));
		}
		return true;
	}

	/**
	 * Purpose:  저장 직전에 화면의 모든 클래스·참여자 상자 위치를 코드의 %% @layout 줄로 적는다.
	 *           옮기지 않은 상자는 위치가 코드에 없어 다시 열 때 처음부터 자동 배치되므로, 저장한 그림과 달라질 수 있다.
	 *           아직 코드에 적지 않은 크기·색·글자 크기와, 코드만으로 다시 그리면 달라질 클래스 상자 크기도 함께 적는다
	 *           (DiagramApplier.stylesToPin), 아직 적지 않은 연결선 경로(DiagramApplier.routesToPin)도 함께 적는다.
	 * Requires: EDT && connectTabs 이후 && tab은 연결된 탭 묶음의 탭
	 * Ensures:  캔버스가 지금 코드로 그려진 상태(마지막 해석 성공 글 == 지금 글)이면
	 *           getText(tab) == RouteComments.writeAll(CanvasMoves.writeAll(CanvasStyles.write(이전 글, 그린 색 문장, 꾸밈).getSource(),
	 *           모든 상자의 화면 위치), 경로).
	 *           이미 같으면 글을 바꾸지 않는다.
	 *           그림이 없거나, 코드에 오류가 있거나, 해석이 아직 끝나지 않았으면 아무것도 바꾸지 않는다.
	 * Effects:  코드 글을 바꾸고(선택된 탭이면 코드창, 커서 위치 유지) 상태 듣는 쪽을 부른다.
	 *           캔버스는 다시 그리지 않는다(캔버스에서만 바꾼 꾸밈이 남는다).
	 * Contract: docs/contracts/layout-comment.md
	 */
	public void pinBoxPositions(Component tab) {
		requireConnectedTab(tab);
		TabState state = states.get(tab);
		if (closed || state == null || state.applier == null || !state.text.equals(state.lastParsedText)) {
			return;
		}
		Map<String, Point> positions = state.applier.positionsToPin();
		if (positions.isEmpty()) {
			return;
		}
		String before = state.text;
		CanvasStyles.Edits looks = state.applier.stylesToPin();
		Map<String, RelationRoute> routes = state.applier.routesToPin();
		// style 문장 위치가 지금 글과 다르면(#109 B1) 꾸밈은 이번에 적지 않고 다음 해석 결과로 적는다
		boolean stale = stylesAreStale(state, before) && hasColor(looks);
		String styledSource;
		Map<String, Set<BoxLook.Aspect>> missed;
		String after;
		try {
			if (stale) {
				styledSource = before;
				missed = looks.aspects();
			}
			else {
				CanvasStyles.Result styled = CanvasStyles.write(before, state.applier.drawnStyles(), looks);
				styledSource = styled.getSource();
				missed = styled.getMissed();
			}
			after = RouteComments.writeAll(CanvasMoves.writeAll(styledSource, positions), routes);
		} catch (RuntimeException e) {
			log.warn("상자 위치·꾸밈을 코드에 적지 못해 코드만 저장합니다", e);
			return;
		}
		if (after.equals(before)) {
			return;
		}
		// 화면 값을 그대로 적을 뿐이므로 다시 그리지 않는다. 다시 그리면 캔버스에서만 바꾼 글·선 꺾임이 지워진다.
		state.applier.rememberPinned(positions);
		state.applier.rememberStyled(looks, missed);
		state.applier.rememberRoutes(routes);
		if (tab == activeTab) {
			int caret = codeArea.getCaretPosition();
			loadingTab = true; // onTextChanged(다시 해석·다시 그림)를 건너뛴다
			try {
				codeArea.setText(after);
			} finally {
				loadingTab = false;
			}
			codeArea.setCaretPosition(caretAfterEdit(before, after, caret));
		}
		state.text = after;
		state.lastParsedText = after;
		state.requestVersion++; // 아직 오지 않은 이전 해석 결과는 버린다
		if (state.stylesPending || stale) {
			// 버린 해석이 미뤄 둔 꾸밈을 적을 차례였다. 저장한 글을 다시 해석해 이어서 적는다
			state.stylesPending = true;
			submitParse(tab, state);
		}
		tabStateListener.accept(tab);
	}

	/**
	 * Requires: 0 <= caret <= before.length() (문자 위치, 0부터)
	 * Ensures: caret이 처음 달라진 위치보다 앞이면 result == caret,
	 *          아니면 result == caret + (after.length() - before.length())를 [0, after.length()]로 자른 값
	 * Effects: 없음
	 */
	static int caretAfterEdit(String before, String after, int caret) {
		int same = 0;
		int limit = Math.min(before.length(), after.length());
		while (same < limit && before.charAt(same) == after.charAt(same)) {
			same++;
		}
		int result = caret < same ? caret : caret + after.length() - before.length();
		return Math.max(0, Math.min(after.length(), result));
	}

	/**
	 * Purpose: lets the file controller keep tab titles and UMLet's "changed" mark in step with the code.
	 * Requires: EDT && listener != null
	 * Ensures: listener is called with the tab after its code text, file or saved state changes,
	 *          and after its canvas is redrawn from the code.
	 * Effects: replaces the previous listener.
	 */
	public void setTabStateListener(Consumer<Component> listener) {
		if (listener == null) {
			throw new IllegalArgumentException("listener가 필요하다");
		}
		tabStateListener = listener;
	}

	/**
	 * Requires: EDT && connectTabs 이후 && tab은 연결된 탭 묶음의 탭 && text != null && text에 '\r'가 없음
	 * Ensures:  getText(tab) == text && getFile(tab) == file && !isModified(tab)
	 *           tab이 지금 선택된 탭이면 코드창 글 == text, 커서는 맨 앞이고, text가 공백만이 아니면 해석을 요청한다.
	 *           선택된 탭이 아니면 그 탭이 선택될 때 해석한다(onTabChanged).
	 * Effects:  탭 상태를 바꾸고 상태 듣는 쪽을 부른다. 이전 해석 결과와 이 탭의 이전 배치 기록(DiagramApplier.forgetLayout)은 버린다.
	 * Contract: docs/contracts/parser-invocation.md
	 */
	public void load(Component tab, String text, File file) {
		requireConnectedTab(tab);
		if (text == null || text.indexOf('\r') >= 0) {
			throw new IllegalArgumentException("줄바꿈이 \\n만 있는 글이 필요하다");
		}
		TabState state = stateFor(tab);
		if (state.applier != null) {
			state.applier.forgetLayout(); // 다른 파일이므로 이 탭에서 전에 그린 상자 위치를 쓰지 않는다(#110 B5)
		}
		state.text = text;
		state.savedText = text;
		state.file = file;
		state.lastParsedText = null;
		state.requestVersion++;
		state.status = parseServiceError == null ? " " : parseServiceError;
		if (tab == activeTab) {
			loadingTab = true;
			ignoreEdits = true;
			try {
				codeArea.setText(text);
				codeArea.setCaretPosition(0);
				status.setText(state.status);
			} finally {
				loadingTab = false;
				ignoreEdits = false;
			}
			forgetUndoHistory(); // 새로 연 파일에서 이전 글로 되돌아가지 않는다
			if (parseService != null && !text.trim().isEmpty()) {
				submitParse(tab, state);
			}
		}
		tabStateListener.accept(tab);
	}

	/**
	 * Requires: EDT && connectTabs 이후 && tab은 연결된 탭 묶음의 탭 && file != null && savedText != null
	 * Ensures:  getFile(tab) == file && isModified(tab) == !getText(tab).equals(savedText)
	 * Effects:  탭 상태를 바꾸고 상태 듣는 쪽을 부른다.
	 */
	public void markSaved(Component tab, File file, String savedText) {
		requireConnectedTab(tab);
		if (file == null || savedText == null) {
			throw new IllegalArgumentException("저장한 파일과 글이 필요하다");
		}
		TabState state = stateFor(tab);
		state.file = file;
		state.savedText = savedText;
		tabStateListener.accept(tab);
	}

	/**
	 * Purpose:  코드 없이 연 탭(.uxf)에서 코드창이 왜 비었는지 상태 줄로 알린다.
	 * Requires: EDT && tab != null && note != null
	 * Ensures:  tab의 상태 줄 글 == note(tab이 지금 탭이면 바로 보인다). 코드 글·파일·저장 상태는 그대로다.
	 *           그 뒤 코드를 입력하면 보통처럼 상태 줄이 바뀐다.
	 * Effects:  탭 상태를 바꾼다. 탭 연결(connectTabs) 전에 불러도 된다.
	 */
	public void showNote(Component tab, String note) {
		if (!SwingUtilities.isEventDispatchThread() || tab == null || note == null) {
			throw new IllegalStateException("EDT에서 탭과 글을 주어 불러야 한다");
		}
		TabState state = stateFor(tab);
		state.status = note;
		if (tab == activeTab) {
			status.setText(note);
		}
	}

	/** Ensures: the .mmd file of tab, or null when the tab was never opened from or saved to a file. */
	public File getFile(Component tab) {
		TabState state = states.get(tab);
		return state == null ? null : state.file;
	}

	/** Ensures: the code text of tab ("" for a tab this panel has not seen yet). */
	public String getText(Component tab) {
		TabState state = states.get(tab);
		return state == null ? "" : state.text;
	}

	/** Ensures: result == the code of tab differs from what was last opened or saved (a new tab counts as saved ""). */
	public boolean isModified(Component tab) {
		TabState state = states.get(tab);
		return state != null && !state.text.equals(state.savedText);
	}

	/** Ensures: result == tab has or had Mermaid code: a file, code text, or a canvas drawn from code. */
	public boolean hasMermaid(Component tab) {
		TabState state = states.get(tab);
		return state != null && (state.file != null || !state.text.isEmpty() || !state.savedText.isEmpty() || state.applier != null);
	}

	/**
	 * Purpose: 닫기 전에 .mmd에 저장되지 않는 캔버스 편집(직접 넣은 요소, 글·선 꺾임 변경, 코드에 적지 못한 색 등)이 있는지 본다.
	 * Requires: EDT
	 * Ensures: 코드로 그린 적이 있는 탭이면 result == 그 applier의 hasCanvasOnlyEdits().
	 *          아직 코드로 그리지 않은 탭이면 result == 캔버스(DrawPanel)에 요소가 있음. 캔버스가 없는 탭이면 false.
	 * Effects: 캔버스를 읽기만 한다.
	 */
	public boolean hasCanvasOnlyEdits(Component tab) {
		TabState state = states.get(tab);
		if (state != null && state.applier != null) {
			return state.applier.hasCanvasOnlyEdits();
		}
		if (tab instanceof JScrollPane && ((JScrollPane) tab).getViewport().getView() instanceof DrawPanel) {
			return !((DrawPanel) ((JScrollPane) tab).getViewport().getView()).getGridElements().isEmpty();
		}
		return false;
	}

	/** Ensures: result == tab has no file and no code text, so a file can be opened into it. */
	public boolean isBlank(Component tab) {
		TabState state = states.get(tab);
		return state == null || state.file == null && state.text.isEmpty();
	}

	private void requireConnectedTab(Component tab) {
		if (!SwingUtilities.isEventDispatchThread() || diagramTabs == null || tab == null || diagramTabs.indexOfComponent(tab) < 0) {
			throw new IllegalStateException("연결된 탭에서 EDT로만 부를 수 있다");
		}
	}

	/**
	 * Ensures: pending parse results can no longer change the canvas.
	 * Effects: closes the parser worker and clears tab state.
	 */
	@Override
	public void close() {
		forgetUndoHistory();
		closed = true;
		if (parseService != null) {
			parseService.close();
		}
		for (TabState state : states.values()) {
			dispose(state);
		}
		states.clear();
	}

	private static void dispose(TabState state) {
		if (state.applier != null) {
			state.applier.dispose();
			state.applier = null;
		}
	}

	/**
	 * Requires: canvas != null && initialWidth >= 0 (Swing 화면 픽셀, 0은 접힘)
	 * Ensures: result.leftComponent instanceof CodeEditorPanel && result.rightComponent == canvas
	 * Effects: 새 패널과 분할 창을 생성하며 canvas를 그 창으로 옮긴다.
	 */
	public static JSplitPane besideCanvas(Component canvas, int initialWidth) {
		return besideCanvas(new CodeEditorPanel(), canvas, initialWidth);
	}

	/**
	 * Requires: editor != null && canvas != null && initialWidth >= 0 (Swing px, 0은 접힘).
	 * Ensures: result.leftComponent == editor && result.rightComponent == canvas.
	 *          창 크기가 정해지거나 바뀌면 양쪽 최소 폭과 현재 가용 폭에 맞춰 위치를 보정한다. 접힌 0은 유지한다.
	 * Effects: creates the split pane, moving canvas into it.
	 */
	public static JSplitPane besideCanvas(CodeEditorPanel editor, Component canvas, int initialWidth) {
		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, editor, canvas);
		split.setDividerLocation(initialWidth);
		split.setResizeWeight(0);
		split.setOneTouchExpandable(true);
		split.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent event) {
				fitCodeDivider(split);
			}
		});
		return split;
	}

	/**
	 * Requires: split는 besideCanvas가 만든 창, 위치와 크기는 Swing px
	 * Ensures: 폭이 정해졌고 접힌 상태가 아니면 0 <= dividerLocation <= max(0, maximumDividerLocation).
	 *          양쪽 최소 폭이 들어갈 공간이 있으면 dividerLocation >= minimumDividerLocation.
	 * Effects: 필요할 때 분할선 위치를 보정한다. 등록된 위치 변경 감지도 호출된다.
	 */
	private static void fitCodeDivider(JSplitPane split) {
		if (split.getWidth() > 0 && split.getDividerLocation() > 0) {
			int maximum = Math.max(0, split.getMaximumDividerLocation());
			int minimum = Math.min(maximum, Math.max(0, split.getMinimumDividerLocation()));
			split.setDividerLocation(Math.max(minimum, Math.min(maximum, split.getDividerLocation())));
		}
	}

	/**
	 * Requires: 없음
	 * Ensures: result == 사용자가 입력한 현재 코드 문자열
	 * Effects: codeArea의 현재 내용을 읽는다.
	 */
	public String getCodeText() {
		return codeArea.getText();
	}

	JTextArea getCodeArea() {
		return codeArea;
	}

	String getStatusText() {
		return status.getText();
	}
}
