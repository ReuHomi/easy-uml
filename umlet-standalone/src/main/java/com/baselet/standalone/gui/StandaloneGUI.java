package com.baselet.standalone.gui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import com.baselet.control.CanCloseProgram;
import com.baselet.control.HandlerElementMap;
import com.baselet.control.Main;
import com.baselet.control.config.Config;
import com.baselet.control.constants.Constants;
import com.baselet.control.util.Path;
import com.baselet.diagram.CurrentDiagram;
import com.baselet.diagram.CustomPreviewHandler;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.diagram.StartUpHelpText;
import com.baselet.element.interfaces.GridElement;
import com.baselet.element.old.custom.CustomElementHandler;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.pane.OwnSyntaxPane;
import com.baselet.util.logging.Logger;
import com.baselet.util.logging.LoggerFactory;
import com.easyuml.app.CodeEditorPanel;
import com.easyuml.app.FontSizeMenu;
import com.easyuml.app.MermaidFiles;
import com.easyuml.app.RouteMenu;
import com.easyuml.app.MermaidFileController;
import com.easyuml.app.SwingDialogs;

public class StandaloneGUI extends BaseGUI {

	public static final String APPLICATION_NAME = "easy-uml";

	/** .uxf 파일로 연 탭의 코드창 상태 줄. 코드창 너비(약 300px)에 한 줄로 들어가게 짧게 쓴다. */
	static final String UXF_NOTE = ".uxf는 코드 없이 그림만 엽니다";

	@Override
	public String getDisplayName() {
		return APPLICATION_NAME;
	}

	@Override
	protected boolean canEditCustomElements() {
		return false;
	}

	private final Logger log = LoggerFactory.getLogger(StandaloneGUI.class);

	private JFrame mainFrame;

	private final MenuBuilder menuBuilder = new MenuBuilder();
	private final StandaloneGUIBuilder guiBuilder = new StandaloneGUIBuilder();

	private final File runningFile;

	public StandaloneGUI(CanCloseProgram main, File runningFile) {
		super(main);
		this.runningFile = runningFile;
	}

	@Override
	public void updateDiagramName(DiagramHandler diagram, String name) {
		JTabbedPane diagramtabs = guiBuilder.getDiagramtabs();
		int index = diagramtabs.indexOfComponent(diagram.getDrawPanel().getScrollPane());
		if (index != -1) {
			diagramtabs.setTitleAt(index, name);
			// update only selected tab to keep scrolling tab position
			((TabComponent) diagramtabs.getTabComponentAt(index)).updateUI();
		}
	}

	@Override
	public void setDiagramChanged(DiagramHandler diagram, boolean changed) {
		MermaidFileController mermaidFiles = guiBuilder.getMermaidFiles();
		// easy-uml: 코드를 다룬 탭은 확대·화면 이동만으로 `*`가 붙지 않게, 코드·캔버스 편집 기준으로 표시한다
		boolean shown = mermaidFiles == null ? changed : mermaidFiles.needsSaving(diagram.getDrawPanel().getScrollPane(), changed);
		String change_string = "";
		if (shown) {
			change_string = " *";
		}

		String name = mermaidFiles == null ? diagram.getName() : mermaidFiles.displayName(diagram.getDrawPanel().getScrollPane(), diagram.getName());
		updateDiagramName(diagram, name + change_string);
	}

	/**
	 * Purpose: easy-uml — Mermaid 코드를 다룬 탭은 .uxf 대신 .mmd 저장과 캔버스 편집 확인을 묻는다.
	 * Ensures: result == MermaidFileController.confirmClose(그 탭); 컨트롤러가 아직 없으면 true.
	 */
	@Override
	public boolean confirmCloseDiagram(DiagramHandler diagram) {
		MermaidFileController mermaidFiles = guiBuilder.getMermaidFiles();
		return mermaidFiles == null || mermaidFiles.confirmClose(diagram.getDrawPanel().getScrollPane());
	}

	/** Ensures: 그림 없이 Mermaid 코드만 있는 탭이면 false(UMLet이 바꿔 쓰지 않게), 그 밖에는 true. */
	@Override
	public boolean canReuseEmptyDiagram(DiagramHandler diagram) {
		MermaidFileController mermaidFiles = guiBuilder.getMermaidFiles();
		return mermaidFiles == null || mermaidFiles.canReuseTab(diagram.getDrawPanel().getScrollPane());
	}

	@Override
	public void setCustomElementChanged(CustomElementHandler handler, boolean changed) {

	}

	@Override
	public void closeWindow() {
		guiBuilder.getMailPanel().closePanel(); // We must close the mailpanel to save the input date
		MermaidFileController mermaidFiles = guiBuilder.getMermaidFiles();
		if ((mermaidFiles == null || mermaidFiles.confirmCloseAll()) && askSaveForAllDirtyDiagrams()) {
			guiBuilder.getCodeEditorPanel().close();
			Path.safeDeleteFile(runningFile, true);
			main.closeProgram();
			System.exit(0); // issue #250: handle closing using a listener (see also handle closing using a listener (see also https://stackoverflow.com/questions/246228/why-does-my-application-still-run-after-closing-main-window)
		}
	}

	private boolean askSaveForAllDirtyDiagrams() {
		boolean ok = true;
		for (DiagramHandler d : Main.getInstance().getDiagrams()) {
			if (!d.askSaveIfDirty()) {
				ok = false;
			}
		}

		if (!getCurrentCustomHandler().closeEntity()) {
			ok = false;
		}
		return ok;
	}

	@Override
	protected void init() {
		mainFrame = guiBuilder.initSwingGui(menuBuilder);
	}

	@Override
	public void showPalette(String palette) {
		super.showPalette(palette);
		guiBuilder.setPaletteActive(palette);
	}

	@Override
	public String getSelectedPalette() {
		return (String) guiBuilder.getPaletteList().getSelectedItem();
	}

	@Override
	public void close(DiagramHandler diagram) {
		guiBuilder.getDiagramtabs().remove(diagram.getDrawPanel().getScrollPane());
		DrawPanel p = getCurrentDiagram();
		if (p != null) {
			CurrentDiagram.getInstance().setCurrentDiagramHandlerAndZoom(p.getHandler());
		}
		else {
			CurrentDiagram.getInstance().setCurrentDiagramHandler(null);
		}
	}

	@Override
	public void open(DiagramHandler diagram) {
		JTabbedPane diagramtabs = guiBuilder.getDiagramtabs();
		diagramtabs.add(diagram.getName(), diagram.getDrawPanel().getScrollPane());
		diagramtabs.setTabComponentAt(diagramtabs.getTabCount() - 1, new TabComponent(diagramtabs, diagram));
		jumpTo(diagram);
		// easy-uml: .uxf에는 Mermaid 코드가 없다. 코드창이 비어 있는 이유를 상태 줄에 적는다.
		CodeEditorPanel editor = guiBuilder.getCodeEditorPanel();
		if (editor != null && !diagram.getFullPathName().isEmpty()) {
			editor.showNote(diagram.getDrawPanel().getScrollPane(), UXF_NOTE);
		}
	}

	/** Ensures: .mmd와 .uxf를 한 창에서 고르는 열기 창(SwingDialogs.chooseFilesToOpen)으로 고른 파일들의 절대 경로. */
	@Override
	public List<String> chooseFilesToOpen() {
		SwingDialogs dialogs = guiBuilder.getDialogs();
		if (dialogs == null) {
			return super.chooseFilesToOpen();
		}
		List<String> paths = new ArrayList<String>();
		for (File file : dialogs.chooseFilesToOpen()) {
			paths.add(file.getAbsolutePath());
		}
		return paths;
	}

	/** Ensures: result == file이 .mmd이고 코드창 컨트롤러가 있음. 그 밖에는 UMLet이 .uxf로 연다. */
	@Override
	public boolean opensItself(File file) {
		return guiBuilder.getMermaidFiles() != null && MermaidFiles.isMermaidFile(file);
	}

	/** Ensures: result == MermaidFileController.open(file). */
	@Override
	public boolean openItself(File file) {
		return guiBuilder.getMermaidFiles().open(file);
	}

	@Override
	public void jumpTo(DiagramHandler diagram) {
		guiBuilder.getDiagramtabs().setSelectedComponent(diagram.getDrawPanel().getScrollPane());
		diagram.getDrawPanel().getSelector().updateSelectorInformation();
		DrawPanel p = getCurrentDiagram();
		if (p != null) {
			CurrentDiagram.getInstance().setCurrentDiagramHandlerAndZoom(p.getHandler());
		}
		else {
			CurrentDiagram.getInstance().setCurrentDiagramHandler(null);
		}
	}

	@Override
	public DrawPanel getCurrentDiagram() {
		JScrollPane scr = (JScrollPane) guiBuilder.getDiagramtabs().getSelectedComponent();
		if (scr != null) {
			return (DrawPanel) scr.getViewport().getView();
		}
		else {
			return null;
		}
	}

	@Override
	public void elementsSelected(Collection<GridElement> selectedElements) {
		super.elementsSelected(selectedElements);
		menuBuilder.elementsSelected(selectedElements);
	}

	@Override
	public void enablePasteMenuEntry() {
		menuBuilder.enablePasteMenuEntry();
	}

	@Override
	public void setCustomPanelEnabled(boolean enable) {
		// 화면에 없는 사용자 정의 편집기가 캔버스를 비활성화하지 않는다.
	}

	@Override
	public void setMailPanelEnabled(boolean enable) {
		guiBuilder.setMailPanelEnabled(enable);
	}

	@Override
	public boolean isMailPanelVisible() {
		return guiBuilder.getMailPanel().isVisible();
	}

	@Override
	public void setCustomElementSelected(boolean selected) {
		// 선택에 따라 켤 사용자 정의 편집 메뉴가 없다.
	}

	@Override
	public void diagramSelected(DiagramHandler handler) {
		updateGrayedOutMenuItems(handler);
	}

	@Override
	public void updateGrayedOutMenuItems(DiagramHandler handler) {
		menuBuilder.updateGrayedOutMenuItems(handler);
	}

	@Override
	public boolean canUndoCode() {
		CodeEditorPanel editor = guiBuilder.getCodeEditorPanel();
		return editor != null && editor.canUndoCode();
	}

	@Override
	public boolean canRedoCode() {
		CodeEditorPanel editor = guiBuilder.getCodeEditorPanel();
		return editor != null && editor.canRedoCode();
	}

	@Override
	public void undoCode() {
		CodeEditorPanel editor = guiBuilder.getCodeEditorPanel();
		if (editor != null) {
			editor.undoCode();
		}
	}

	@Override
	public void redoCode() {
		CodeEditorPanel editor = guiBuilder.getCodeEditorPanel();
		if (editor != null) {
			editor.redoCode();
		}
	}

	@Override
	public void enableSearch(boolean enable) {
		guiBuilder.getSearchField().requestFocus();
	}

	@Override
	public int getMainSplitPosition() {
		return Config.getInstance().getMain_split_position();
	}

	@Override
	public int getRightSplitPosition() {
		return Config.getInstance().getRight_split_position();
	}

	@Override
	public int getMailSplitPosition() {
		return Config.getInstance().getMail_split_position(); // must return stored value in Constants, otherwise 0 will be returned in case of a closed panel
	}

	@Override
	public Frame getMainFrame() {
		return mainFrame;
	}

	@Override
	public CustomElementHandler getCurrentCustomHandler() {
		return guiBuilder.getCustomHandler();
	}

	@Override
	public OwnSyntaxPane getPropertyPane() {
		return guiBuilder.getPropertyTextPane();
	}

	@Override
	public void setValueOfZoomDisplay(int i) {
		JComboBox zoomComboBox = guiBuilder.getZoomComboBox();
		// This method should just set the value without ActionEvent therefore we remove the listener temporarily
		if (zoomComboBox != null) {
			zoomComboBox.removeActionListener(guiBuilder.getZoomListener());
			zoomComboBox.setSelectedIndex(i - 1);
			zoomComboBox.addActionListener(guiBuilder.getZoomListener());
		}
	}

	@Override
	public void focusPropertyPane() {
		// 분리된 속성 패널로 포커스를 옮기지 않는다.
	}

	@Override
	public JPopupMenu getContextMenu(GridElement element) {
		JPopupMenu menu = super.getContextMenu(element);
		DiagramHandler handler = HandlerElementMap.getHandlerForElement(element);
		menu.add(FontSizeMenu.create(handler, handler.getDrawPanel().getSelector().getSelectedElements()));
		menu.add(RouteMenu.create(handler, handler.getDrawPanel().getSelector().getSelectedElements()));
		return menu;
	}

	@Override
	public void setCursor(Cursor cursor) {
		if (mainFrame != null) {
			mainFrame.setCursor(cursor);
		}
	}

	@Override
	public void requestFocus() {
		mainFrame.requestFocus();
	}

	@Override
	public void setLookAndFeel(String newui, JFrame optionframe) {
		try {
			Frame topFrame = getMainFrame();
			boolean isDarkMode = Config.getInstance().getUiManager().equals(Constants.FLAT_DARCULA_THEME);
			DiagramHandler diagramHandler = CurrentDiagram.getInstance().getDiagramHandler();
			CustomElementHandler customElementHandler = getCurrentCustomHandler();
			OwnSyntaxPane propertyPane = getPropertyPane();

			UIManager.setLookAndFeel(newui);
			SwingUtilities.updateComponentTreeUI(topFrame);
			SwingUtilities.updateComponentTreeUI(optionframe);

			Color background = isDarkMode ? new Color(40, 40, 40) : Color.WHITE;
			Color foreground = isDarkMode ? Color.LIGHT_GRAY : Color.BLACK;

			if (diagramHandler != null && diagramHandler.getDrawPanel() != null) {
				updatePropertyPaneTheme(propertyPane, background, foreground);
				propertyPane.setLineHighlightColor(isDarkMode);
				updateStartupHelpText(diagramHandler.getDrawPanel());
			}

			if (customElementHandler != null) {
				if (customElementHandler.getCodePane() != null) {
					updateCustomElementHandlerTheme(customElementHandler, background, foreground);
					customElementHandler.getCodePane().setLineHighlightColor(isDarkMode);
				}
				if (customElementHandler.getPreviewHandler() != null) {
					updatePreviewPanelTheme(customElementHandler.getPreviewHandler(), background, foreground);
				}
			}
			topFrame.pack();
			optionframe.pack();

		} catch (ClassNotFoundException | InstantiationException | IllegalAccessException | UnsupportedLookAndFeelException e) {
			log.error("Cannot set LookAndFeel", e);
		}
	}

	private void updateStartupHelpText(DrawPanel drawPanel) {
		StartUpHelpText helpText = drawPanel.getStartupHelpText();
		if (helpText != null) {
			helpText.updateHtmlBackground();
			helpText.repaint();
		}
	}

	private void updatePreviewPanelTheme(CustomPreviewHandler handler, Color background, Color foreground) {
		if (Objects.nonNull(handler.getDrawPanel())) {
			handler.getDrawPanel().setBackground(background);
			handler.getDrawPanel().setForeground(foreground);
		}
	}

	private void updateCustomElementHandlerTheme(CustomElementHandler handler, Color background, Color foreground) {
		handler.getCodePane().getTextComponent().setBackground(background);
		handler.getCodePane().getTextComponent().setForeground(foreground);
		handler.getCodePane().getScrollPane().getGutter().setBackground(background);

		handler.getCodePane().repaint();
	}

	private void updatePropertyPaneTheme(OwnSyntaxPane pane, Color background, Color foreground) {
		pane.getTextComponent().setBackground(background);
		pane.getTextComponent().setForeground(foreground);
	}

	@Override
	public boolean hasExtendedContextMenu() {
		return true;
	}

	@Override
	public boolean saveWindowSizeInConfig() {
		return true;
	}
}
