package com.baselet.control;

import java.util.HashMap;

import com.baselet.diagram.DiagramHandler;
import com.baselet.element.interfaces.GridElement;

public class HandlerElementMap {

	/**
	 * Workaround to avoid storing the handler directly in the GridElement
	 * (necessary as a first step in the direction of GridElements which do not know where they are painted)
	 */
	private static HashMap<GridElement, DiagramHandler> gridElementToHandlerMapping = new HashMap<GridElement, DiagramHandler>();

	public static DiagramHandler getHandlerForElement(GridElement element) {
		return gridElementToHandlerMapping.get(element);
	}

	public static DiagramHandler setHandlerForElement(GridElement element, DiagramHandler handler) {
		return gridElementToHandlerMapping.put(element, handler);
	}

	/**
	 * easy-uml: 닫은 다이어그램의 요소를 이 맵에서 지운다. 지우지 않으면 이 정적 맵이 닫은 캔버스 전체를 잡아
	 * 메모리에서 풀리지 않는다(이슈 #110 B3). 다른 다이어그램의 요소는 그대로 둔다.
	 */
	public static void removeHandler(DiagramHandler handler) {
		gridElementToHandlerMapping.values().removeIf(mapped -> mapped == handler);
	}

}
