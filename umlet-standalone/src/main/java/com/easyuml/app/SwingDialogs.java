package com.easyuml.app;

import java.awt.Component;
import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.plaf.basic.BasicFileChooserUI;

import com.baselet.control.config.Config;
import com.baselet.diagram.Notifier;

/** MermaidFileController.Dialogs with Swing file choosers and option panes. Remembers the last folder in UMLet's config. */
public final class SwingDialogs implements MermaidFileController.Dialogs {

	private static final String TITLE = "easy-uml";

	private final Component parent;
	private final FileNameExtensionFilter mermaidFilter = new FileNameExtensionFilter("Mermaid 코드 (*.mmd)", MermaidFiles.EXTENSION);
	private final FileNameExtensionFilter pngFilter = new FileNameExtensionFilter("PNG 그림 (*.png)", "png");
	private final FileNameExtensionFilter jpgFilter = new FileNameExtensionFilter("JPG 그림 (*.jpg)", "jpg", "jpeg");

	/** Requires: parent may be null (dialogs are then centred on the screen). */
	public SwingDialogs(Component parent) {
		this.parent = parent;
	}

	@Override
	public File chooseFileToOpen() {
		JFileChooser chooser = chooser(mermaidFilter);
		chooser.setDialogTitle("Mermaid 코드 열기");
		if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
			return null;
		}
		return remember(chooser.getSelectedFile());
	}

	@Override
	public File chooseFileToSave(File suggested) {
		JFileChooser chooser = chooser(mermaidFilter);
		chooser.setDialogTitle("Mermaid 코드 저장");
		suggest(chooser, suggested);
		if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
			return null;
		}
		return remember(chooser.getSelectedFile());
	}

	/**
	 * Ensures: the chosen file; when its name has no png/jpg extension the extension of the selected filter is added.
	 *          null when cancelled.
	 */
	@Override
	public File chooseImageFile(File suggested) {
		JFileChooser chooser = chooser(pngFilter);
		chooser.addChoosableFileFilter(jpgFilter);
		chooser.setDialogTitle("PNG·JPG로 내보내기");
		if (ImageExport.JPG.equals(ImageExport.formatOf(suggested))) {
			chooser.setFileFilter(jpgFilter);
		}
		suggest(chooser, suggested);
		// 파일 유형을 바꾸면 이름의 확장자도 따라 바꾼다(diagram.png → diagram.jpg)
		// "모든 파일"처럼 PNG·JPG가 아닌 필터를 고르면 이름을 그대로 둔다
		chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
			if (e.getNewValue() == jpgFilter) {
				followFormat(chooser, ImageExport.JPG);
			}
			else if (e.getNewValue() == pngFilter) {
				followFormat(chooser, ImageExport.PNG);
			}
		});
		if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
			return null;
		}
		FileFilter filter = chooser.getFileFilter();
		String format = filter == jpgFilter ? ImageExport.JPG : ImageExport.PNG;
		return remember(ImageExport.withImageExtension(chooser.getSelectedFile(), format));
	}

	@Override
	public boolean confirmDiscardCanvasEdits(String name) {
		Object[] options = { "저장하지 않고 닫기", "취소" };
		String where = name == null ? "이 새 다이어그램" : name;
		int answer = JOptionPane.showOptionDialog(parent,
				where + "에 캔버스에서 직접 바꾼 내용이 있습니다.\n"
						+ "(상자의 색·크기, 직접 추가하거나 지운 요소, 선 모양 등)\n\n"
						+ ".mmd 파일에는 Mermaid 코드만 저장되므로 이 내용은 닫으면 사라집니다.\n\n"
						+ "지금 보이는 그림이 필요하면 [취소]를 누른 뒤\n"
						+ "File > PNG·JPG로 내보내기(Ctrl+E)로 그림 파일을 저장하세요.",
				TITLE, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]);
		return answer == 0;
	}

	@Override
	public boolean confirmOverwrite(File file) {
		return JOptionPane.showConfirmDialog(parent, file.getName() + "이(가) 이미 있습니다.\n바꾸시겠습니까?", TITLE,
				JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
	}

	@Override
	public MermaidFileController.SaveChoice askSaveChanges(String name) {
		Object[] options = { "저장", "저장 안 함", "취소" };
		int answer = JOptionPane.showOptionDialog(parent, name == null ? "아직 파일로 저장하지 않은 새 다이어그램입니다.\n변경 내용을 저장하시겠습니까?" : "변경 내용을 " + name + "에 저장하시겠습니까?", TITLE,
				JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
		if (answer == 0) {
			return MermaidFileController.SaveChoice.SAVE;
		}
		if (answer == 1) {
			return MermaidFileController.SaveChoice.DISCARD;
		}
		return MermaidFileController.SaveChoice.CANCEL;
	}

	@Override
	public void showError(String message) {
		JOptionPane.showMessageDialog(parent, message, TITLE, JOptionPane.ERROR_MESSAGE);
	}

	@Override
	public void showInfo(String message) {
		Notifier.getInstance().showInfo(message);
	}

	private static void followFormat(JFileChooser chooser, String format) {
		if (chooser.getUI() instanceof BasicFileChooserUI) {
			BasicFileChooserUI ui = (BasicFileChooserUI) chooser.getUI();
			String name = ui.getFileName();
			if (name != null) {
				ui.setFileName(ImageExport.nameForFormat(name, format));
			}
		}
		else if (chooser.getSelectedFile() != null) {
			File file = chooser.getSelectedFile();
			chooser.setSelectedFile(new File(file.getParentFile(), ImageExport.nameForFormat(file.getName(), format)));
		}
	}

	private JFileChooser chooser(FileNameExtensionFilter filter) {
		JFileChooser chooser = new JFileChooser(Config.getInstance().getOpenFileHome());
		chooser.setAcceptAllFileFilterUsed(true);
		chooser.addChoosableFileFilter(filter);
		chooser.setFileFilter(filter);
		return chooser;
	}

	private void suggest(JFileChooser chooser, File suggested) {
		if (suggested == null) {
			return;
		}
		File dir = suggested.getAbsoluteFile().getParentFile();
		if (suggested.getParentFile() != null && dir != null && dir.isDirectory()) {
			chooser.setCurrentDirectory(dir);
		}
		chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), suggested.getName()));
	}

	private File remember(File file) {
		File dir = file.getAbsoluteFile().getParentFile();
		if (dir != null) {
			Config.getInstance().setOpenFileHome(dir.getAbsolutePath());
		}
		return file;
	}
}
