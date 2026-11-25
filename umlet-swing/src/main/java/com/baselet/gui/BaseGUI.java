package com.baselet.gui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Frame;
import java.io.File;
import java.util.Collection;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.UIManager;
import javax.swing.plaf.InsetsUIResource;

import com.baselet.control.CanCloseProgram;
import com.baselet.control.HandlerElementMap;
import com.baselet.control.Main;
import com.baselet.control.config.Config;
import com.baselet.control.enums.Program;
import com.baselet.diagram.CustomPreviewHandler;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.diagram.io.OpenFileChooser;
import com.baselet.element.facet.common.GroupFacet;
import com.baselet.element.facet.common.LinkFacet;
import com.baselet.element.interfaces.GridElement;
import com.baselet.element.old.custom.CustomElement;
import com.baselet.element.old.custom.CustomElementHandler;
import com.baselet.gui.menu.MenuFactorySwing;
import com.baselet.gui.pane.OwnSyntaxPane;
import com.baselet.util.logging.Logger;
import com.baselet.util.logging.LoggerFactory;

public abstract class BaseGUI {

	private static final Logger log = LoggerFactory.getLogger(BaseGUI.class);

	protected CanCloseProgram main;
	protected Collection<GridElement> selected_elements;
	protected boolean paletteEdited = false;

	public BaseGUI(CanCloseProgram main) {
		this.main = main;
	}

	public final void initGUI() {
		try {
			UIManager.setLookAndFeel(Config.getInstance().getUiManager());
		} catch (Exception e) { // If the LookAndFeel cannot be set, it gets logged (without stacktrace) and the default style is used
			log.error(e.getMessage());
		}

		initGUIParameters();
		// this.setLayout(new BorderLayout());

		init();
		// this.requestFocus();
	}

	public abstract void focusPropertyPane();

	public String getDisplayName() {
		return Program.getInstance().getProgramName();
	}

	protected boolean canEditCustomElements() {
		return true;
	}

	public JPopupMenu getContextMenu(GridElement e) {
		MenuFactorySwing menuFactory = MenuFactorySwing.getInstance();

		JPopupMenu contextMenu = new JPopupMenu();
		GridElement editedGridElement = Main.getInstance().getEditedGridElement();
		if ((editedGridElement != null) && (editedGridElement.getSetting(LinkFacet.LINK) != null)) {
			contextMenu.add(menuFactory.createOpenLinkMenu());
		}
		if (e instanceof CustomElement && canEditCustomElements()) {
			contextMenu.add(menuFactory.createEditSelected());
		}

		if (!(HandlerElementMap.getHandlerForElement(e) instanceof CustomPreviewHandler)) {
			contextMenu.add(menuFactory.createDelete());
			contextMenu.add(menuFactory.createCopy());
			contextMenu.add(menuFactory.createCut());
		}
		JMenuItem group = menuFactory.createGroup();
		contextMenu.add(group);
		if (selected_elements.size() < 2) {
			group.setEnabled(false);
		}

		JMenuItem ungroup = menuFactory.createUngroup();
		contextMenu.add(ungroup);
		if (GroupFacet.getElementGroupValSafe(e.getGroup()) == null) {
			ungroup.setEnabled(false);
		}

		contextMenu.add(menuFactory.createSetColor(true));
		contextMenu.add(menuFactory.createSetColor(false));

		contextMenu.add(createAlignmentMenu(menuFactory));
		contextMenu.add(createLayerMenu(menuFactory));

		return contextMenu;
	}

	private JMenu createLayerMenu(MenuFactorySwing menuFactory) {
		JMenu layerMenu = menuFactory.createLayerUp();
		layerMenu.setEnabled(!selected_elements.isEmpty());
		return layerMenu;
	}

	private JMenu createAlignmentMenu(MenuFactorySwing menuFactory) {
		JMenu alignmentMenu = menuFactory.createAlign();
		alignmentMenu.setEnabled(selected_elements.size() > 1); // only enable when at least 2 elements are selected
		return alignmentMenu;
	}

	public void elementsSelected(Collection<GridElement> selectedElements) {
		selected_elements = selectedElements;
	}

	protected void initGUIParameters() {
		UIManager.put("TabbedPane.selected", Color.white);
		UIManager.put("TabbedPane.tabInsets", new InsetsUIResource(0, 4, 1, 0));
		UIManager.put("TabbedPane.contentBorderInsets", new InsetsUIResource(0, 0, 0, 0));
	}

	public void setPaletteEdited(boolean isEdited) {
		paletteEdited = isEdited;
	}

	public boolean getPaletteEdited() {
		return paletteEdited;
	}

	public abstract CustomElementHandler getCurrentCustomHandler();

	public abstract void setCustomPanelEnabled(boolean enable);

	public abstract void setMailPanelEnabled(boolean enable);

	public abstract boolean isMailPanelVisible();

	public abstract void updateDiagramName(DiagramHandler diagram, String name);

	public abstract void setDiagramChanged(DiagramHandler diagram, boolean changed);

	public abstract void setCustomElementChanged(CustomElementHandler handler, boolean changed);

	public abstract void closeWindow();

	protected abstract void init();

	public abstract String getSelectedPalette();

	public void showPalette(String palette) {
		Config.getInstance().setLastUsedPalette(palette);
	}

	public abstract void open(DiagramHandler diagram);

	public abstract void jumpTo(DiagramHandler diagram);

	public abstract void close(DiagramHandler diagram);

	public abstract DrawPanel getCurrentDiagram();

	public abstract void enablePasteMenuEntry();

	public abstract void setCustomElementSelected(boolean selected);

	public abstract void diagramSelected(DiagramHandler handler);

	public void enableSearch(@SuppressWarnings("unused") boolean enable) {
		/* do nothing */
	}

	public abstract int getMainSplitPosition();

	public abstract int getMailSplitPosition();

	public abstract int getRightSplitPosition();

	public abstract OwnSyntaxPane getPropertyPane();

	public abstract void setValueOfZoomDisplay(int i);

	public abstract boolean hasExtendedContextMenu();

	public abstract boolean saveWindowSizeInConfig();

	public void afterSaving() {
		/* do nothing */
	}

	/**
	 * Purpose:  easy-uml — 다이어그램 탭을 닫기 전에 저장하지 않은 Mermaid 코드를 지킬 기회를 준다.
	 * Ensures:  result == 닫아도 됨. 기본 구현은 늘 true(UMLet 원래 동작).
	 * Effects:  재정의한 GUI는 질문 창을 띄우거나 파일을 쓸 수 있다.
	 */
	public boolean confirmCloseDiagram(@SuppressWarnings("unused") DiagramHandler diagram) {
		return true;
	}

	/**
	 * Purpose:  easy-uml — UMLet은 요소와 되돌리기 기록이 없는 마지막 탭을 "빈 탭"으로 보고 새 다이어그램이나 .uxf로 바꿔 쓴다.
	 *           그림 없이 Mermaid 코드만 있는 탭은 비어 있지 않으므로 GUI가 막을 수 있게 한다.
	 * Ensures:  result == 그 탭을 바꿔 써도 됨. 기본 구현은 늘 true(UMLet 원래 동작).
	 * Effects:  없음
	 */
	public boolean canReuseEmptyDiagram(@SuppressWarnings("unused") DiagramHandler diagram) {
		return true;
	}

	/**
	 * Purpose:  easy-uml — File > 열기와 캔버스 우클릭 열기가 띄우는 파일 선택 창을 GUI가 바꿀 수 있게 한다.
	 * Ensures:  result == 고른 파일들의 절대 경로(취소하면 빈 목록). 기본 구현은 UMLet 열기 창(.uxf만).
	 * Effects:  파일 선택 창을 띄운다.
	 */
	public List<String> chooseFilesToOpen() {
		return new OpenFileChooser().getFilesToOpen(getMainFrame());
	}

	/**
	 * Purpose:  easy-uml — .uxf가 아닌 파일(.mmd)을 GUI가 맡아 열 수 있게 한다. Main.doOpen이 열기 전에 묻는다.
	 * Ensures:  result == file을 UMLet 대신 openItself로 연다. 기본 구현은 늘 false(UMLet 원래 동작).
	 * Effects:  없음
	 */
	public boolean opensItself(@SuppressWarnings("unused") File file) {
		return false;
	}

	/**
	 * Requires: EDT && opensItself(file)
	 * Ensures:  result == file을 열었거나, 이미 열린 탭으로 옮겼다. 열지 못하면 이유를 보이고 false.
	 * Effects:  탭을 만들거나 고른다. 기본 구현은 아무것도 하지 않고 false.
	 */
	public boolean openItself(@SuppressWarnings("unused") File file) {
		return false;
	}

	public abstract void setCursor(Cursor cursor);

	public abstract void requestFocus();

	public void updateGrayedOutMenuItems(@SuppressWarnings("unused") DiagramHandler handler) {
		/* do nothing */
	}

	/**
	 * Purpose:  easy-uml은 캔버스를 다시 그릴 때 캔버스 명령 기록을 비우고, 캔버스 편집은 코드에 적는다.
	 *           그래서 캔버스에서 되돌릴 명령이 없을 때 편집 메뉴의 되돌리기는 지금 탭의 코드 기록을 쓴다.
	 * Ensures:  result == 지금 탭의 코드에 되돌릴 편집이 있음. 기본 구현은 false.
	 * Effects:  없음
	 */
	public boolean canUndoCode() {
		return false;
	}

	/** Ensures: result == 지금 탭의 코드에 다시 할 편집이 있음. 기본 구현은 false. Effects: 없음 */
	public boolean canRedoCode() {
		return false;
	}

	/** Effects: 지금 탭의 코드를 한 단계 되돌린다. 기본 구현은 아무것도 하지 않는다. */
	public void undoCode() {
		/* do nothing */
	}

	/** Effects: 지금 탭의 코드를 한 단계 다시 한다. 기본 구현은 아무것도 하지 않는다. */
	public void redoCode() {
		/* do nothing */
	}

	public abstract Frame getMainFrame();

	public void setLookAndFeel(String newui, JFrame optionframe) {
		/* do nothing */
	}

}
