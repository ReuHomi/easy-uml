package com.easyuml.app;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

import com.baselet.diagram.DiagramHandler;
import com.baselet.element.facet.common.FontSizeFacet;
import com.baselet.element.interfaces.GridElement;
import com.baselet.gui.command.ChangePanelAttributes;
import com.baselet.gui.command.Command;
import com.baselet.gui.command.Macro;

public final class FontSizeMenu {
	private static final String FONT_SIZE = FontSizeFacet.INSTANCE.getKeyWithSep();
	private static final int DEFAULT_SIZE = 14;

	private FontSizeMenu() {}

	/**
	 * Requires: EDT에서 호출 && handler != null && selectedElements != null && 모든 선택 요소가 handler에 속함.
	 * Ensures: 메뉴는 10·12·14(기본)·16·18·20·24·28·32를 제공하며, 선택 요소가 없으면 비활성화됨.
	 * Effects: 크기를 고르면 메뉴를 열 때 선택한 요소의 패널 글을 바꾸고, 실제 변경만 한 건의 되돌리기 기록에 남김.
	 */
	public static JMenu create(DiagramHandler handler, Collection<? extends GridElement> selectedElements) {
		List<GridElement> selection = new ArrayList<>(selectedElements);
		JMenu menu = new JMenu("글자 크기");
		menu.setEnabled(!selection.isEmpty());
		for (int size : new int[] { 10, 12, DEFAULT_SIZE, 16, 18, 20, 24, 28, 32 }) {
			JMenuItem item = new JMenuItem(size == DEFAULT_SIZE ? size + " (기본)" : Integer.toString(size));
			item.addActionListener(event -> apply(handler, selection, size));
			menu.add(item);
		}
		return menu;
	}

	private static void apply(DiagramHandler handler, List<GridElement> selection, int size) {
		List<Command> changes = new ArrayList<>();
		for (GridElement element : selection) {
			String oldText = element.getPanelAttributes();
			String newText = withFontSize(oldText, size);
			if (!oldText.equals(newText)) {
				changes.add(new ChangePanelAttributes(element, oldText, newText, 0, 0));
			}
		}
		if (!changes.isEmpty()) {
			handler.getController().executeCommand(new Macro(changes));
		}
	}

	/**
	 * Requires: panelText != null && 줄 구분은 UMLet 패널 글과 같이 LF && size는 메뉴의 글자 크기 중 하나.
	 * Ensures: 14면 fontsize= 줄을 모두 지움. 다른 크기는 기존 설정을 제자리에서 바꾸거나 없으면 끝에 추가함.
	 *          그 밖의 줄 내용과 순서는 유지함.
	 * Effects: 없음.
	 */
	static String withFontSize(String panelText, int size) {
		String[] lines = panelText.split("\n", -1);
		List<String> updated = new ArrayList<>(lines.length + 1);
		String setting = FONT_SIZE + size;
		boolean found = false;
		for (String line : lines) {
			if (line.startsWith(FONT_SIZE)) {
				found = true;
				if (size != DEFAULT_SIZE) {
					updated.add(setting);
				}
			}
			else {
				updated.add(line);
			}
		}
		if (!found && size != DEFAULT_SIZE) {
			if (panelText.isEmpty()) {
				return setting;
			}
			updated.add(updated.size() - (panelText.endsWith("\n") ? 1 : 0), setting);
		}
		return String.join("\n", updated);
	}
}
