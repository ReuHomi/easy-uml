package com.easyuml.sequence;

/**
 * 글 한 줄의 크기를 잰다. 값은 확대 100%(grid 10) 기준 px.
 */
public interface TextMeasurer {

	double width(String line);

	double lineHeight();
}
