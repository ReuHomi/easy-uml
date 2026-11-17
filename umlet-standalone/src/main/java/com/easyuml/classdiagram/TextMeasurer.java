package com.easyuml.classdiagram;

/**
 * 패널 글 한 줄의 크기를 잰다. 단위는 확대 100% 기준 px.
 * 설계: docs/class/design.md 7절
 */
public interface TextMeasurer {

	/**
	 * Requires: line은 서식 표시(`*`, `_`, `/`로 감싸기)와 `\<<` 이스케이프가 남아 있는 패널 글 한 줄
	 * Ensures:  result >= 0 == 서식을 적용해 그렸을 때의 너비
	 */
	double width(String line);

	/** Ensures: result > 0 == UMLet DrawHandler.textHeightMax()에 해당하는 한 줄 높이 */
	double lineHeight();
}
