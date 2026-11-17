package com.easyuml.classdiagram;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;

import com.baselet.control.StringStyle;
import com.baselet.control.enums.FormatLabels;

/**
 * UMLet 기본 글꼴(SansSerif 14pt, 확대 100%)로 재는 측정기. 화면 없이 동작한다.
 */
public final class FontTextMeasurer implements TextMeasurer {

	private static final int FONT_SIZE = 14;
	private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);

	private final Font plain = new Font(Font.SANS_SERIF, Font.PLAIN, FONT_SIZE);

	@Override
	public double width(String line) {
		StringStyle style = StringStyle.analyzeFormatLabels(StringStyle.replaceNotEscaped(line));
		String text = style.getStringWithoutMarkup();
		if (text.isEmpty()) {
			return 0;
		}
		int fontStyle = Font.PLAIN;
		if (style.getFormat().contains(FormatLabels.BOLD)) {
			fontStyle |= Font.BOLD;
		}
		if (style.getFormat().contains(FormatLabels.ITALIC)) {
			fontStyle |= Font.ITALIC;
		}
		return new TextLayout(text, plain.deriveFont(fontStyle), CONTEXT).getAdvance();
	}

	@Override
	public double lineHeight() {
		TextLayout layout = new TextLayout("Hy", plain, CONTEXT);
		return layout.getAscent() + layout.getDescent();
	}
}
