package com.baselet.diagram;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import com.baselet.gui.menu.MenuFactorySwing;

@SuppressWarnings("serial")
public class DiagramPopupMenu extends JPopupMenu {

	public DiagramPopupMenu(boolean extendedForStandaloneGUI) {
		final MenuFactorySwing menuFactory = MenuFactorySwing.getInstance();

		add(menuFactory.createPaste(true));
		if (extendedForStandaloneGUI) { // Extended is true for StandaloneGUI
			add(menuFactory.createNew());
			JMenuItem open = menuFactory.createOpen(); // easy-uml: File > 열기와 같은 창(.mmd·.uxf)
			open.setText("열기...");
			add(open);
			add(menuFactory.createClose());
			add(menuFactory.createRecentFiles());
			JMenuItem saveUxf = menuFactory.createSaveAs();
			saveUxf.setText("UXF로 저장...");
			add(saveUxf);
		}
		add(menuFactory.createExportAs());
		add(menuFactory.createMailTo());
		add(menuFactory.createPrint());

		addPopupMenuListener(new PopupMenuListener() {
			@Override
			public void popupMenuCanceled(PopupMenuEvent e) {}

			@Override
			public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {}

			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
				menuFactory.updateDiagramDependendComponents();
			}
		});
	}
}
