package com.easyuml.sequence;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * 실제 글꼴로 재는 기본 측정기. 화면 없이 BufferedImage로 잰다.
 * 기본 글꼴은 UMLet 기본 크기 14pt, 확대 100% 기준.
 */
public final class AwtTextMeasurer implements TextMeasurer {

	private final FontMetrics metrics;

	public AwtTextMeasurer() {
		this(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
	}

	public AwtTextMeasurer(Font font) {
		BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			metrics = g.getFontMetrics(font);
		} finally {
			g.dispose();
		}
	}

	@Override
	public double width(String line) {
		return metrics.stringWidth(line == null ? "" : line);
	}

	@Override
	public double lineHeight() {
		return metrics.getHeight();
	}
}
