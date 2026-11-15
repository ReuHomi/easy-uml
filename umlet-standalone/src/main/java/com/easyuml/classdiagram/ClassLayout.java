package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 변환 결과. 클래스 상자(모델 순서) 다음 연결선(index 순서).
 * 설계: docs/class/design.md 2절
 */
public final class ClassLayout {

	private final List<ElementSpec> elements;

	public ClassLayout(List<ElementSpec> elements) {
		this.elements = Collections.unmodifiableList(new ArrayList<ElementSpec>(elements));
	}

	public List<ElementSpec> getElements() {
		return elements;
	}

	/** 없으면 null. */
	public ElementSpec find(String key) {
		for (ElementSpec e : elements) {
			if (e.getKey().equals(key)) {
				return e;
			}
		}
		return null;
	}
}
