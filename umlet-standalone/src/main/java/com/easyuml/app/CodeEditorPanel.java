package com.easyuml.app;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.baselet.control.basics.geom.Point;
import com.baselet.diagram.DrawPanel;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.ParseService;
import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.sync.CanvasMoves;

public final class CodeEditorPanel extends JPanel implements AutoCloseable {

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
	private boolean closed;

	private static final class TabState {
		String text = "";
		String status = " ";
		String lastParsedText;
		long requestVersion;
		DiagramApplier applier;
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
		Set<Component> openTabs = Collections.newSetFromMap(new IdentityHashMap<Component, Boolean>());
		for (int i = 0; i < diagramTabs.getTabCount(); i++) {
			openTabs.add(diagramTabs.getComponentAt(i));
		}
		states.keySet().retainAll(openTabs);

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
		try {
			codeArea.setText(current == null ? "" : current.text);
			status.setText(current == null ? " " : current.status);
			codeArea.setEnabled(current != null);
		} finally {
			loadingTab = false;
		}
		if (parseService != null && current != null && !current.text.trim().isEmpty()
				&& !current.text.equals(current.lastParsedText)) {
			submitParse(selected, current);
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
		TabState state = stateFor(activeTab);
		state.text = codeArea.getText();
		state.requestVersion++;
		if (parseService == null) {
			state.status = parseServiceError == null ? "파서를 사용할 수 없다" : parseServiceError;
			status.setText(state.status);
			return;
		}
		state.status = " ";
		status.setText(state.status);
		if (!state.text.trim().isEmpty()) {
			submitParse(activeTab, state);
		}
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
					state.applier = new DiagramApplier(panel.getHandler(), moves -> onBoxesMoved(tab, moves));
				}
				state.applier.apply(result);
				state.status = " ";
				state.lastParsedText = text;
			} catch (RuntimeException e) {
				state.status = "캔버스 반영 실패: " + e.getMessage();
			}
		}
		else {
			ParseError error = result.getErrors().get(0);
			state.status = error.getRange() == null ? error.getMessage()
					: error.getRange().getStart().getLine() + "번째 줄: " + error.getMessage();
			state.lastParsedText = text;
		}
		status.setText(state.status);
	}

	/**
	 * Purpose: writes boxes moved on the canvas back into the code as layout comments.
	 * Requires: EDT; moves maps model names to box top-left at 100% zoom, absolute (layout-comment.md 2).
	 * Ensures: when tab is the active tab, the code text becomes CanvasMoves.writeAll(previous text, moves)
	 *          and the caret stays on the same text; otherwise nothing changes.
	 *          If writing fails the code is unchanged and the status line shows the reason.
	 * Effects: replaces the code text, which triggers the usual parse and canvas update.
	 * Contract: docs/contracts/layout-comment.md
	 */
	void onBoxesMoved(Component tab, Map<String, Point> moves) {
		if (closed || activeTab != tab || !states.containsKey(tab)) {
			return;
		}
		String before = codeArea.getText();
		String after;
		try {
			after = CanvasMoves.writeAll(before, moves);
		} catch (RuntimeException e) {
			states.get(tab).status = "옮긴 위치를 코드에 적지 못했다: " + e.getMessage();
			status.setText(states.get(tab).status);
			return;
		}
		if (after.equals(before)) {
			return;
		}
		int caret = codeArea.getCaretPosition();
		codeArea.setText(after);
		codeArea.setCaretPosition(caretAfterEdit(before, after, caret));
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
	 * Ensures: pending parse results can no longer change the canvas.
	 * Effects: closes the parser worker and clears tab state.
	 */
	@Override
	public void close() {
		closed = true;
		if (parseService != null) {
			parseService.close();
		}
		states.clear();
	}

	/**
	 * Requires: canvas != null && initialWidth >= 220 (확대 전 Swing 화면 픽셀)
	 * Ensures: result.leftComponent instanceof CodeEditorPanel && result.rightComponent == canvas
	 * Effects: 새 패널과 분할 창을 생성하며 canvas를 그 창으로 옮긴다.
	 */
	public static JSplitPane besideCanvas(Component canvas, int initialWidth) {
		return besideCanvas(new CodeEditorPanel(), canvas, initialWidth);
	}

	/**
	 * Requires: editor != null && canvas != null && initialWidth >= 220.
	 * Ensures: result.leftComponent == editor && result.rightComponent == canvas.
	 * Effects: creates the split pane, moving canvas into it.
	 */
	public static JSplitPane besideCanvas(CodeEditorPanel editor, Component canvas, int initialWidth) {
		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, editor, canvas);
		split.setDividerLocation(initialWidth);
		split.setResizeWeight(0);
		split.setOneTouchExpandable(true);
		return split;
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
