package com.easyuml.sequence;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;

/**
 * UMLet 요소 하나를 만드는 데 필요한 값.
 * ElementFactorySwing.create(id, bounds, panelAttributes, additionalAttributes, handler)의 인자와 같다.
 */
public final class ElementSpec {

	/** 이번 변환 안의 짝짓기 키. 예: "participant:A", "lifeline:A", "message:3" */
	public final String key;
	public final ElementId id;
	/** 캔버스 원점 기준 절대 좌표, 확대 100%(grid 10) 기준 px */
	public final Rectangle bounds;
	public final String panelAttributes;
	/** Relation만 쓴다. 점 목록, bounds 왼쪽 위 기준 상대 좌표, 확대 100% 기준 px. 그 밖에는 "" */
	public final String additionalAttributes;

	public ElementSpec(String key, ElementId id, Rectangle bounds, String panelAttributes, String additionalAttributes) {
		this.key = key;
		this.id = id;
		this.bounds = bounds.copy();
		this.panelAttributes = panelAttributes;
		this.additionalAttributes = additionalAttributes;
	}

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof ElementSpec)) {
			return false;
		}
		ElementSpec e = (ElementSpec) o;
		return key.equals(e.key) && id == e.id && bounds.equals(e.bounds)
				&& panelAttributes.equals(e.panelAttributes) && additionalAttributes.equals(e.additionalAttributes);
	}

	@Override
	public int hashCode() {
		return key.hashCode();
	}

	@Override
	public String toString() {
		return key + " " + id + " (" + bounds.getX() + ", " + bounds.getY() + ", " + bounds.getWidth() + ", " + bounds.getHeight() + ") "
				+ panelAttributes.replace("\n", "\\n") + " [" + additionalAttributes + "]";
	}
}
