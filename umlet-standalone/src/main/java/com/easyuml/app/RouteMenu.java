package com.easyuml.app;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.swing.JMenuItem;

import com.baselet.diagram.DiagramHandler;
import com.baselet.element.interfaces.GridElement;

/** 오른쪽 단추 메뉴 "선 자동 경로로": 고른 연결선의 `%% @route` 줄을 지워 자동 경로로 되돌린다(#45 2단계). */
public final class RouteMenu {

	static final String LABEL = "선 자동 경로로";

	private RouteMenu() {}

	/**
	 * Requires: EDT에서 호출 && handler != null && selectedElements != null
	 * Ensures:  메뉴를 열 때 고른 요소 중 코드에 경로가 적힌 연결선이 있으면 켜지고, 없으면 꺼진다.
	 * Effects:  누르면 그 선들의 `%% @route` 줄을 코드에서 지운다(DiagramApplier.resetRoutes). 다시 그리면 자동 경로가 된다.
	 */
	public static JMenuItem create(DiagramHandler handler, Collection<? extends GridElement> selectedElements) {
		List<GridElement> selection = new ArrayList<GridElement>(selectedElements);
		DiagramApplier applier = DiagramApplier.of(handler);
		JMenuItem item = new JMenuItem(LABEL);
		item.setEnabled(applier != null && applier.hasRoute(selection));
		item.addActionListener(event -> {
			DiagramApplier current = DiagramApplier.of(handler);
			if (current != null) {
				current.resetRoutes(selection);
			}
		});
		return item;
	}
}
