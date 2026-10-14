package com.easyuml.app;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

public final class CodeEditorPanel extends JPanel {

	private final JTextArea codeArea = new JTextArea();

	public CodeEditorPanel() {
		super(new BorderLayout(0, 8));
		setBorder(new EmptyBorder(10, 10, 10, 10));
		setMinimumSize(new Dimension(220, 0));

		JLabel title = new JLabel("Mermaid 코드");
		codeArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
		codeArea.setTabSize(2);
		codeArea.getAccessibleContext().setAccessibleName("Mermaid 코드 입력");

		JLabel status = new JLabel("<html>현재 코드는 저장되지 않으며<br>다이어그램에 반영되지 않습니다.</html>");
		status.setFont(status.getFont().deriveFont(11f));
		add(title, BorderLayout.NORTH);
		add(new JScrollPane(codeArea), BorderLayout.CENTER);
		add(status, BorderLayout.SOUTH);
	}

	/**
	 * Requires: canvas != null && initialWidth >= 220 (확대 전 Swing 화면 픽셀)
	 * Ensures: result.leftComponent instanceof CodeEditorPanel && result.rightComponent == canvas
	 * Effects: 새 패널과 분할 창을 생성하며 canvas를 그 창으로 옮긴다.
	 */
	public static JSplitPane besideCanvas(Component canvas, int initialWidth) {
		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new CodeEditorPanel(), canvas);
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
}
