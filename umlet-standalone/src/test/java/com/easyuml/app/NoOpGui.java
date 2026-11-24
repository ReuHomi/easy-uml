package com.easyuml.app;

import java.awt.Cursor;
import java.awt.Frame;

import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.old.custom.CustomElementHandler;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.pane.OwnSyntaxPane;

/** UMLet 명령(Controller.executeCommand)이 부르는 GUI 자리를 채우는 빈 GUI. 창을 만들지 않는다. */
final class NoOpGui extends BaseGUI {

	NoOpGui() {
		super(() -> {});
	}

	@Override
	public void focusPropertyPane() {}

	@Override
	public CustomElementHandler getCurrentCustomHandler() {
		return null;
	}

	@Override
	public void setCustomPanelEnabled(boolean enable) {}

	@Override
	public void setMailPanelEnabled(boolean enable) {}

	@Override
	public boolean isMailPanelVisible() {
		return false;
	}

	@Override
	public void updateDiagramName(DiagramHandler diagram, String name) {}

	@Override
	public void setDiagramChanged(DiagramHandler diagram, boolean changed) {}

	@Override
	public void setCustomElementChanged(CustomElementHandler handler, boolean changed) {}

	@Override
	public void closeWindow() {}

	@Override
	protected void init() {}

	@Override
	public String getSelectedPalette() {
		return null;
	}

	@Override
	public void open(DiagramHandler diagram) {}

	@Override
	public void jumpTo(DiagramHandler diagram) {}

	@Override
	public void close(DiagramHandler diagram) {}

	@Override
	public DrawPanel getCurrentDiagram() {
		return null;
	}

	@Override
	public void enablePasteMenuEntry() {}

	@Override
	public void setCustomElementSelected(boolean selected) {}

	@Override
	public void diagramSelected(DiagramHandler handler) {}

	@Override
	public int getMainSplitPosition() {
		return 0;
	}

	@Override
	public int getMailSplitPosition() {
		return 0;
	}

	@Override
	public int getRightSplitPosition() {
		return 0;
	}

	@Override
	public OwnSyntaxPane getPropertyPane() {
		return null;
	}

	@Override
	public void setValueOfZoomDisplay(int i) {}

	@Override
	public boolean hasExtendedContextMenu() {
		return false;
	}

	@Override
	public boolean saveWindowSizeInConfig() {
		return false;
	}

	@Override
	public void setCursor(Cursor cursor) {}

	@Override
	public void requestFocus() {}

	@Override
	public Frame getMainFrame() {
		return null;
	}
}
