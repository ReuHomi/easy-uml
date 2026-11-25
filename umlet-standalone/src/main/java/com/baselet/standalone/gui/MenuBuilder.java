package com.baselet.standalone.gui;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Collection;

import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

import com.baselet.control.constants.MenuConstants;
import com.baselet.control.constants.SystemInfo;
import com.baselet.diagram.CustomPreviewHandler;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.PaletteHandler;
import com.baselet.element.facet.common.GroupFacet;
import com.baselet.element.interfaces.GridElement;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.BrowserLauncher;
import com.baselet.gui.CurrentGui;
import com.baselet.gui.menu.MenuFactorySwing;
import com.easyuml.app.MermaidFileController;

public class MenuBuilder {

	private MenuFactorySwing menuFactory;
	private JMenu editMenu;
	private JMenuItem editUndo;
	private JMenuItem editRedo;
	private JMenuItem editDelete;
	private JMenuItem editSelectAll;
	private JMenuItem editGroup;
	private JMenuItem editUngroup;
	private JMenuItem editCut;
	private JMenuItem editCopy;
	private JMenuItem editPaste;
	private JToggleButton mailButton;

	public JMenuBar createMenu(JPanel searchPanel, JPanel zoomPanel, JToggleButton mailButton, MermaidFileController mermaidFiles) {
		/*********** CREATE MENU *****************/
		JMenuBar menu = new JMenuBar();
		menuFactory = MenuFactorySwing.getInstance();

		JMenu fileMenu = new JMenu(MenuConstants.FILE);
		fileMenu.setMnemonic(KeyEvent.VK_F);
		fileMenu.add(menuFactory.createNew());
		// easy-uml: 열기 하나로 .mmd와 .uxf를 모두 연다(Ctrl+O). 고른 파일의 확장자로 나눠 연다(StandaloneGUI.opensItself).
		// MMD로 저장·MMD로 다른 이름으로 저장은 각각 Ctrl+S, Ctrl+Shift+S를 쓴다.
		// 아래 UXF로 저장은 단축키 없이 기존 UMLet 저장 대화창을 연다.
		fileMenu.add(openItem(menuFactory.createOpen()));
		fileMenu.add(mermaidItem("MMD로 저장", "Mermaid 코드를 .mmd 파일로 저장합니다", KeyEvent.VK_S, false, mermaidFiles::save));
		fileMenu.add(mermaidItem("MMD로 다른 이름으로 저장...", "Mermaid 코드를 새 .mmd 파일로 저장합니다", KeyEvent.VK_S, true, mermaidFiles::saveAs));
		fileMenu.add(mermaidItem("PNG·JPG로 내보내기...", "캔버스 그림 전체를 PNG나 JPG 파일로 저장합니다", KeyEvent.VK_E, false, mermaidFiles::exportImage));
		fileMenu.addSeparator();
		fileMenu.add(menuFactory.createClose());
		fileMenu.add(menuFactory.createRecentFiles());
		fileMenu.addSeparator();
		fileMenu.add(menuFactory.createGenerate());
		fileMenu.add(menuFactory.createGenerateOptions());
		fileMenu.addSeparator();
		JMenuItem saveUxf = menuFactory.createSaveAs();
		saveUxf.setText("UXF로 저장...");
		saveUxf.setToolTipText("캔버스를 UMLet 형식(.uxf) 파일로 저장합니다. 기존 파일 이름과 위치를 먼저 보여 줍니다");
		fileMenu.add(saveUxf);
		fileMenu.add(withoutShortcut(menuFactory.createExport()));
		fileMenu.add(menuFactory.createExportAs());
		fileMenu.add(menuFactory.createMailTo());
		fileMenu.addSeparator();
		fileMenu.add(menuFactory.createOptions());
		fileMenu.addSeparator();
		fileMenu.add(menuFactory.createPrint());
		fileMenu.addSeparator();
		fileMenu.add(menuFactory.createExit());
		menu.add(fileMenu);

		editMenu = new JMenu(MenuConstants.EDIT);
		editMenu.setMnemonic(KeyEvent.VK_E);
		editMenu.add(editUndo = menuFactory.createUndo());
		editMenu.add(editRedo = menuFactory.createRedo());
		editMenu.add(editDelete = menuFactory.createDelete());
		editMenu.addSeparator();
		editMenu.add(editSelectAll = menuFactory.createSelectAll());
		editMenu.add(editGroup = menuFactory.createGroup());
		editMenu.add(editUngroup = menuFactory.createUngroup());
		editMenu.addSeparator();
		editMenu.add(editCopy = menuFactory.createCopy());
		editMenu.add(editCut = menuFactory.createCut());
		editMenu.add(editPaste = menuFactory.createPaste(false));
		menu.add(editMenu);
		editDelete.setEnabled(false);
		editGroup.setEnabled(false);
		editCut.setEnabled(false);
		editPaste.setEnabled(false);
		editUngroup.setEnabled(false);

		JMenu helpMenu = new JMenu(MenuConstants.HELP);
		helpMenu.setMnemonic(KeyEvent.VK_H);
		JMenuItem repository = new JMenuItem("easy-uml 저장소");
		repository.addActionListener(e -> BrowserLauncher.openURL("https://github.com/ReuHomi/easy-uml"));
		helpMenu.add(repository);
		JMenuItem about = menuFactory.createAboutProgram();
		about.setText("About " + StandaloneGUI.APPLICATION_NAME);
		helpMenu.add(about);
		menu.add(helpMenu);

		menu.add(searchPanel);
		menu.add(zoomPanel);
		this.mailButton = mailButton;
		menu.add(mailButton);

		return menu;
	}

	/** Ensures: a menu item that runs action on the EDT, with Ctrl(+Shift)+key (Cmd on macOS) as shortcut and a tooltip. */
	private static JMenuItem mermaidItem(String text, String tooltip, int key, boolean shift, Runnable action) {
		JMenuItem item = new JMenuItem(text);
		item.setToolTipText(tooltip);
		int mask = SystemInfo.META_KEY.getMaskDown() | (shift ? InputEvent.SHIFT_DOWN_MASK : 0);
		item.setAccelerator(KeyStroke.getKeyStroke(key, mask));
		item.addActionListener(e -> action.run());
		return item;
	}

	/**
	 * Purpose: UMLet 열기 항목(Ctrl+O)을 .mmd·.uxf 공용 열기로 쓴다. 누르면 Main.doOpenFromFileChooser가
	 *          StandaloneGUI.chooseFilesToOpen의 창을 띄우고, 고른 파일마다 Main.doOpen이 확장자로 나눠 연다.
	 * Ensures: item의 글이 "열기..."이고 단축키는 그대로다.
	 */
	static JMenuItem openItem(JMenuItem item) {
		item.setText("열기...");
		item.setToolTipText("Mermaid 코드(.mmd)나 UMLet 그림(.uxf)을 엽니다. .uxf는 코드 없이 그림만 열립니다");
		return item;
	}

	/** Purpose: UMLet .uxf 항목의 단축키를 Mermaid 항목에 넘긴다. 메뉴로는 계속 쓸 수 있다. */
	private static JMenuItem withoutShortcut(JMenuItem item) {
		item.setAccelerator(null);
		return item;
	}

	public void elementsSelected(Collection<GridElement> selectedElements) {
		if (selectedElements.isEmpty()) {
			editDelete.setEnabled(false);
			editGroup.setEnabled(false);
			editCut.setEnabled(false);
			// menu_edit_copy must remain enabled even if no entity is selected to allow the export of the full diagram to the system clipboard.
		}
		else {
			editDelete.setEnabled(true);
			editCut.setEnabled(true);

			boolean allElementsInGroup = true;
			for (GridElement e : selectedElements) {
				if (GroupFacet.getElementGroupValSafe(e.getGroup()) == null) {
					allElementsInGroup = false;
				}
			}
			editUngroup.setEnabled(allElementsInGroup);
			editGroup.setEnabled(!allElementsInGroup && selectedElements.size() > 1);
		}
	}

	public void enablePasteMenuEntry() {
		editPaste.setEnabled(true);
	}

	public void setCustomElementEditMenuEnabled(boolean enabled) {
		editGroup.setEnabled(enabled);
		editUngroup.setEnabled(enabled);
		editDelete.setEnabled(enabled);
		editCut.setEnabled(enabled);
		editPaste.setEnabled(enabled);
		editCopy.setEnabled(enabled);
		editSelectAll.setEnabled(enabled);
	}

	public void updateGrayedOutMenuItems(DiagramHandler handler) {
		// These menuitems only get changed if this is not the palette or custompreview
		if (!(handler instanceof PaletteHandler) && !(handler instanceof CustomPreviewHandler)) {
			menuFactory.updateDiagramDependendComponents();

			if (handler == null || handler.getDrawPanel().getGridElements().isEmpty()) {
				mailButton.setEnabled(false);
			}
			else {
				mailButton.setEnabled(true);
			}
		}

		// The menu_edit menuitems always work with the actual selected diagram (diagram, palette or custompreview), therefore we change it everytime
		if (handler == null || handler.getDrawPanel().getGridElements().isEmpty()) {
			editCopy.setEnabled(false);
			editSelectAll.setEnabled(false);
		}
		else if (handler instanceof CustomPreviewHandler) {
			setCustomElementEditMenuEnabled(false);
		}
		else {
			editMenu.setEnabled(true); // must be set to enabled explicitely because it could be deactivated from CustomPreview
			setCustomElementEditMenuEnabled(true);
		}

		// easy-uml: 캔버스 기록이 비어도 코드 기록이 있으면 켠다(메뉴가 꺼져 있으면 Cmd/Ctrl+Z가 동작하지 않는다)
		BaseGUI gui = CurrentGui.getInstance().getGui();
		boolean codeUndo = gui != null && gui.canUndoCode();
		boolean codeRedo = gui != null && gui.canRedoCode();
		editUndo.setEnabled(handler != null && (handler.getController().isUndoable() || codeUndo));
		editRedo.setEnabled(handler != null && (handler.getController().isRedoable() || codeRedo));
	}
}
