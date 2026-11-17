package com.easyuml.classdiagram;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;

/**
 * UMLet 요소 하나를 만드는 데 필요한 값. ElementFactorySwing.create의 인자와 같다.
 * 설계: docs/class/design.md 2절, 3절
 */
public final class ElementSpec {

	private final String key;
	private final ElementId id;
	private final Rectangle bounds;
	private final String panelAttributes;
	private final String additionalAttributes;

	/**
	 * Requires: key: class는 "class:<name>" 또는 "relation:<index>",
	 *           sequence는 "participant:<name>", "lifeline:<name>", "message:<문장 위치>"
	 *           bounds: 캔버스 원점 기준 절대 좌표, 확대 100%(grid 10) 기준 px
	 *           additionalAttributes: Relation이면 "x1;y1;x2;y2;..."(bounds 왼쪽 위 기준 상대 좌표), 그 밖은 ""
	 */
	public ElementSpec(String key, ElementId id, Rectangle bounds, String panelAttributes, String additionalAttributes) {
		this.key = key;
		this.id = id;
		this.bounds = bounds;
		this.panelAttributes = panelAttributes;
		this.additionalAttributes = additionalAttributes;
	}

	public String getKey() {
		return key;
	}

	public ElementId getId() {
		return id;
	}

	public Rectangle getBounds() {
		return bounds;
	}

	public String getPanelAttributes() {
		return panelAttributes;
	}

	public String getAdditionalAttributes() {
		return additionalAttributes;
	}

	@Override
	public String toString() {
		return key + " " + id + " " + bounds + " [" + additionalAttributes + "]";
	}
}
