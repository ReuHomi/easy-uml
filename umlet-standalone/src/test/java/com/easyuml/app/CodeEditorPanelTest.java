package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import javax.swing.JPanel;
import javax.swing.JSplitPane;

import org.junit.Test;

public class CodeEditorPanelTest {

	@Test
	public void placesEditableCodeBesideExistingCanvas() {
		JPanel canvas = new JPanel();
		JSplitPane split = CodeEditorPanel.besideCanvas(canvas, 300);
		assertTrue(split.getLeftComponent() instanceof CodeEditorPanel);
		assertSame(canvas, split.getRightComponent());

		CodeEditorPanel editor = (CodeEditorPanel) split.getLeftComponent();
		assertTrue(editor.getCodeArea().isEditable());
		editor.getCodeArea().setText("classDiagram\nA <|-- B");
		assertEquals("classDiagram\nA <|-- B", editor.getCodeText());
	}
}
