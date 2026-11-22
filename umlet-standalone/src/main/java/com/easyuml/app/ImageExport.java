package com.easyuml.app;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.SwingUtilities;

import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.io.OutputHandler;
import com.baselet.element.Selector;
import com.baselet.element.interfaces.GridElement;

/** PNG·JPG export of one diagram, reusing UMLet's image output (requirement R18). */
public final class ImageExport {

	public static final String PNG = "png";
	public static final String JPG = "jpg";

	private ImageExport() {}

	/**
	 * Requires: 없음
	 * Ensures:  file 이름이 ".png"로 끝나면 PNG, ".jpg"나 ".jpeg"로 끝나면 JPG(대소문자 무시), 그 밖이면 null
	 * Effects:  없음
	 */
	public static String formatOf(File file) {
		if (file == null) {
			return null;
		}
		String name = file.getName().toLowerCase(Locale.ROOT);
		if (name.endsWith(".png")) {
			return PNG;
		}
		if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
			return JPG;
		}
		return null;
	}

	/**
	 * Purpose:  내보내기 창에서 파일 유형을 바꾸면 이름의 확장자를 따라 바꾼다.
	 * Requires: name != null && (format == PNG || format == JPG)
	 * Ensures:  name이 ".png", ".jpg", ".jpeg"로 끝나면(대소문자 무시) 그 확장자를 "." + format으로 바꾼 이름, 아니면 name 그대로
	 * Effects:  없음
	 */
	public static String nameForFormat(String name, String format) {
		String lower = name.toLowerCase(Locale.ROOT);
		for (String ext : new String[] { ".png", ".jpg", ".jpeg" }) {
			if (lower.endsWith(ext)) {
				return name.substring(0, name.length() - ext.length()) + "." + format;
			}
		}
		return name;
	}

	/**
	 * Requires: file != null && (defaultFormat == PNG || defaultFormat == JPG)
	 * Ensures:  formatOf(file) != null이면 result == file, 아니면 result == 같은 폴더의 (이름 + "." + defaultFormat)
	 *           따라서 formatOf(result) != null
	 * Effects:  없음
	 */
	public static File withImageExtension(File file, String defaultFormat) {
		return formatOf(file) != null ? file : new File(file.getPath() + "." + defaultFormat);
	}

	/**
	 * Purpose:  캔버스의 그림 전체를 그림 파일로 저장한다. 선택한 요소만 내보내는 UMLet 동작은 쓰지 않는다.
	 * Requires: EDT && handler != null && handler의 캔버스에 요소가 하나 이상 && (format == PNG || format == JPG) && file != null
	 * Ensures:  정상 반환이면 file은 확대 100%(UMLet 설정의 내보내기 배율 적용) 기준으로 그린 format 그림이다.
	 *           실패하면 IOException이고 기존 file은 그대로다.
	 * Effects:  내보내는 동안 선택을 풀었다가 원래대로 되돌린다. UMLet이 내보내는 동안 확대를 잠시 100%로 바꿨다가 되돌린다.
	 *           MermaidFiles.replace로 임시 파일에 쓴 뒤 file 자리로 옮긴다.
	 */
	public static void write(DiagramHandler handler, String format, File file) throws IOException {
		if (!SwingUtilities.isEventDispatchThread()) {
			throw new IllegalStateException("내보내기는 EDT에서만 가능하다");
		}
		if (!PNG.equals(format) && !JPG.equals(format)) {
			throw new IllegalArgumentException("PNG·JPG만 내보낼 수 있다: " + format);
		}
		if (handler.getDrawPanel().getGridElements().isEmpty()) {
			throw new IOException("내보낼 그림이 없습니다.");
		}
		Selector selector = handler.getDrawPanel().getSelector();
		List<GridElement> selected = new ArrayList<GridElement>(selector.getSelectedElements());
		selector.deselectAll(); // UMLet은 선택한 요소만 내보내므로, 전체를 내보내려고 잠시 푼다
		try {
			MermaidFiles.replace(file.toPath(), temp -> {
				OutputHandler.createAndOutputToFile(format, temp.toFile(), handler);
				if (Files.size(temp) == 0) {
					throw new IOException("그림 파일을 만들지 못했습니다.");
				}
			});
		} finally {
			if (!selected.isEmpty()) {
				selector.select(selected);
			}
		}
	}
}
