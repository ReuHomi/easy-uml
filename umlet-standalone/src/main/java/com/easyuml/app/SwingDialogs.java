package com.easyuml.app;

import java.awt.Component;
import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileFilter;
import javax.swing.filechooser.FileNameExtensionFilter;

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
		int answer = JOptionPane.showOptionDialog(parent,
				name + " 탭에 캔버스에서 직접 바꾼 내용이 있습니다.\n\n"
						+ "상자의 색·크기, 직접 추가하거나 지운 요소, 선 모양처럼\n"
						+ "캔버스에서 바꾼 내용은 .mmd 파일에 저장되지 않습니다.\n"
						+ "이대로 닫으면 이 내용은 사라집니다.\n\n"
						+ "보관하려면 [취소]를 누른 뒤 File > Save로 .uxf 파일을 저장하세요.",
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
		int answer = JOptionPane.showOptionDialog(parent, "변경 내용을 " + name + "에 저장하시겠습니까?", TITLE,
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
