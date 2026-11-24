package com.easyuml.classdiagram;

/**
 * 다른 글자 크기(`fontsize=`)로 그린 글을 기본 측정기(14pt)의 비례로 잰다. 캔버스 접근 없음.
 */
public final class ScaledTextMeasurer implements TextMeasurer {

	/** UMLet 기본 글자 크기. FontTextMeasurer와 FontSizeMenu의 기본값과 같다. */
	public static final int DEFAULT_FONT_SIZE = 14;

	private final TextMeasurer base;
	private final double factor;

	private ScaledTextMeasurer(TextMeasurer base, double factor) {
		this.base = base;
		this.factor = factor;
	}

	/**
	 * Requires: base != null && fontSize == null || fontSize >= 1
	 * Ensures:  fontSize == null 또는 DEFAULT_FONT_SIZE이면 result == base,
	 *           아니면 result.width(l) == base.width(l) · fontSize / 14 && result.lineHeight() == base.lineHeight() · fontSize / 14
	 * Effects:  없음
	 */
	public static TextMeasurer of(TextMeasurer base, Integer fontSize) {
		if (fontSize == null || fontSize == DEFAULT_FONT_SIZE) {
			return base;
		}
		if (fontSize < 1) {
			throw new IllegalArgumentException("글자 크기는 1 이상이어야 한다: " + fontSize);
		}
		return new ScaledTextMeasurer(base, fontSize / (double) DEFAULT_FONT_SIZE);
	}

	@Override
	public double width(String line) {
		return base.width(line) * factor;
	}

	@Override
	public double lineHeight() {
		return base.lineHeight() * factor;
	}
}
