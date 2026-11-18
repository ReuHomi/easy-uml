package com.easyuml.app;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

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

import com.baselet.diagram.DrawPanel;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.ParseService;
import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.ParseResult;

public final class CodeEditorPanel extends JPanel implements AutoCloseable {

	private final JTextArea codeArea = new JTextArea();
	private final JLabel status = new JLabel(" ");
	private final Map<Component, TabState> states = new IdentityHashMap<Component, TabState>();
	private final MermaidParser testParser;
	private final long quietMillis;
	private JTabbedPane diagramTabs;
	private Component activeTab;
	private ParseService parseService;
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
		this(null, ParseService.DEFAULT_QUIET_MS);
	}

	CodeEditorPanel(MermaidParser parser, long quietMillis) {
		super(new BorderLayout(0, 8));
		testParser = parser;
		this.quietMillis = quietMillis;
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
	 *          edits are submitted through ParseService and callbacks are delivered on EDT.
	 * Effects: registers a tab listener, creates and warms a background parser.
	 * Contract: docs/contracts/parser-invocation.md
	 */
	public void connectTabs(JTabbedPane tabs) {
		if (!SwingUtilities.isEventDispatchThread() || tabs == null || diagramTabs != null) {
			throw new IllegalStateException("탭 연결은 EDT에서 한 번만 가능하다");
		}
		diagramTabs = tabs;
		tabs.addChangeListener(event -> onTabChanged());
		parseService = testParser == null
				? ParseService.forRepository(SwingUtilities::invokeLater, (text, result) -> {})
				: new ParseService(testParser, quietMillis, SwingUtilities::invokeLater, (text, result) -> {});
		parseService.warmUp();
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
		loadingTab = true;
		try {
			codeArea.setText(current == null ? "" : current.text);
			status.setText(current == null ? " " : current.status);
			codeArea.setEnabled(current != null);
		} finally {
			loadingTab = false;
		}
		if (current != null && !current.text.trim().isEmpty() && !current.text.equals(current.lastParsedText)) {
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
		if (loadingTab || closed || activeTab == null || parseService == null) {
			return;
		}
		TabState state = stateFor(activeTab);
		state.text = codeArea.getText();
		state.requestVersion++;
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
					state.applier = new DiagramApplier(panel.getHandler());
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
