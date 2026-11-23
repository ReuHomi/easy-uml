package com.easyuml.sync;

import java.util.Objects;

/**
 * 상자 하나에서 코드에 적을 수 있는 꾸밈: 크기, 배경·테두리 색, 글자 크기.
 * 값은 UMLet 요소에서 읽은 그대로다(색은 `bg=`·`fg=`의 값, 글자 크기는 `fontsize=`의 값, 없으면 null).
 */
public final class BoxLook {

	/** 코드에 적는 꾸밈의 종류. */
	public enum Aspect {
		SIZE, BACKGROUND, FOREGROUND, FONT
	}

	private final int width;
	private final int height;
	private final String background;
	private final String foreground;
	private final String fontSize;

	/**
	 * Requires: width, height는 확대 100%(grid 10) 기준 px
	 *           && background·foreground·fontSize는 UMLet 패널 글의 값, 설정이 없으면 null
	 */
	public BoxLook(int width, int height, String background, String foreground, String fontSize) {
		this.width = width;
		this.height = height;
		this.background = background;
		this.foreground = foreground;
		this.fontSize = fontSize;
	}

	public int getWidth() {
		return width;
	}

	public int getHeight() {
		return height;
	}

	public String getBackground() {
		return background;
	}

	public String getForeground() {
		return foreground;
	}

	public String getFontSize() {
		return fontSize;
	}

	/** Ensures: aspect 하나가 this와 other에서 같은가 */
	public boolean same(BoxLook other, Aspect aspect) {
		switch (aspect) {
			case SIZE:
				return width == other.width && height == other.height;
			case BACKGROUND:
				return Objects.equals(background, other.background);
			case FOREGROUND:
				return Objects.equals(foreground, other.foreground);
			default:
				return Objects.equals(fontSize, other.fontSize);
		}
	}

	/** Ensures: aspect만 source의 값이고 나머지는 this의 값인 새 BoxLook */
	public BoxLook with(BoxLook source, Aspect aspect) {
		switch (aspect) {
			case SIZE:
				return new BoxLook(source.width, source.height, background, foreground, fontSize);
			case BACKGROUND:
				return new BoxLook(width, height, source.background, foreground, fontSize);
			case FOREGROUND:
				return new BoxLook(width, height, background, source.foreground, fontSize);
			default:
				return new BoxLook(width, height, background, foreground, source.fontSize);
		}
	}

	@Override
	public boolean equals(Object obj) {
		if (!(obj instanceof BoxLook)) {
			return false;
		}
		BoxLook o = (BoxLook) obj;
		for (Aspect aspect : Aspect.values()) {
			if (!same(o, aspect)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public int hashCode() {
		return Objects.hash(width, height, background, foreground, fontSize);
	}

	@Override
	public String toString() {
		return width + "x" + height + " bg=" + background + " fg=" + foreground + " fontsize=" + fontSize;
	}
}
