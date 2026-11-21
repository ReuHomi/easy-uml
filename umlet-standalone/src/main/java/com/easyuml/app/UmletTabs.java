package com.easyuml.app;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;

import com.baselet.control.Main;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.CurrentGui;

/** MermaidFileController.Tabs over UMLet's diagram tabs: each tab is the scroll pane of one DiagramHandler. */
public final class UmletTabs implements MermaidFileController.Tabs {

	private final JTabbedPane diagramTabs;

	public UmletTabs(JTabbedPane diagramTabs) {
		if (diagramTabs == null) {
			throw new IllegalArgumentException("diagramTabs가 필요하다");
		}
		this.diagramTabs = diagramTabs;
	}

	@Override
	public Component selected() {
		return diagramTabs.getSelectedComponent();
	}

	@Override
	public List<Component> all() {
		List<Component> result = new ArrayList<Component>();
		for (int i = 0; i < diagramTabs.getTabCount(); i++) {
			result.add(diagramTabs.getComponentAt(i));
		}
		return result;
	}

	/**
	 * Purpose: Main.doNew와 같지만 바로(동기로) 새 탭을 만든다. doNew는 나중에 실행되고, 마지막 탭이 비어 있으면 만들지 않는다.
	 * Requires: EDT && UMLet 창이 떠 있음
	 * Ensures: result == 새 DiagramHandler의 탭(스크롤 창) && result가 all()에 있다
	 * Effects: Main의 다이어그램 목록에 더하고 창에 탭을 연다(그 탭이 선택된다).
	 */
	@Override
	public Component createTab() {
		Main main = Main.getInstance();
		DiagramHandler diagram = new DiagramHandler(null);
		main.getDiagrams().add(diagram);
		CurrentGui.getInstance().getGui().open(diagram);
		if (main.getDiagrams().size() == 1) {
			main.setPropertyPanelToGridElement(null);
		}
		return diagram.getDrawPanel().getScrollPane();
	}

	@Override
	public void select(Component tab) {
		CurrentGui.getInstance().getGui().jumpTo(handlerOf(tab));
	}

	@Override
	public boolean canvasIsEmpty(Component tab) {
		return handlerOf(tab).getDrawPanel().getGridElements().isEmpty();
	}

	/**
	 * Ensures: handlerOf(tab).isChanged() == modified, and the tab title is redrawn (StandaloneGUI.setDiagramChanged
	 *          asks MermaidFileController.displayName for the .mmd file name).
	 * Effects: changes UMLet's changed flag and tab title.
	 */
	@Override
	public void showModified(Component tab, boolean modified) {
		DiagramHandler handler = handlerOf(tab);
		handler.setChanged(modified);
		BaseGUI gui = CurrentGui.getInstance().getGui();
		if (gui != null) {
			gui.setDiagramChanged(handler, modified); // setChanged only notifies on a change; the title may still need the file name
		}
	}

	@Override
	public void exportImage(Component tab, String format, File file) throws IOException {
		ImageExport.write(handlerOf(tab), format, file);
	}

	/** Requires: tab is one of all(). Ensures: the DiagramHandler drawn in tab. */
	public static DiagramHandler handlerOf(Component tab) {
		DrawPanel panel = (DrawPanel) ((JScrollPane) tab).getViewport().getView();
		return panel.getHandler();
	}
}
