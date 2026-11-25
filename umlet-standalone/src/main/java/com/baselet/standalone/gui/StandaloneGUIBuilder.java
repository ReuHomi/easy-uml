package com.baselet.standalone.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;

import javax.imageio.ImageIO;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.WindowConstants;

import com.baselet.control.config.Config;
import com.baselet.control.constants.Constants;
import com.baselet.control.enums.Program;
import com.baselet.diagram.CurrentDiagram;
import com.baselet.diagram.DiagramHandler;
import com.baselet.gui.BaseGUIBuilder;
import com.baselet.gui.filedrop.FileDrop;
import com.baselet.gui.filedrop.FileDropListener;
import com.baselet.gui.listener.GUIListener;
import com.baselet.gui.listener.UmletWindowFocusListener;
import com.easyuml.app.CodeEditorPanel;
import com.easyuml.app.MermaidFileController;
import com.easyuml.app.SwingDialogs;
import com.easyuml.app.UmletTabs;

public class StandaloneGUIBuilder extends BaseGUIBuilder {

	private JComboBox zoomComboBox;
	private ZoomListener zoomListener;

	private JTextField searchField;
	private JTabbedPane diagramtabs;
	private JToggleButton mailButton;
	private CodeEditorPanel codeEditorPanel;
	private MermaidFileController mermaidFiles;
	private SwingDialogs dialogs;

	public CodeEditorPanel getCodeEditorPanel() {
		return codeEditorPanel;
	}

	/** Ensures: the .mmd save/open/export controller, or null before initSwingGui. */
	public MermaidFileController getMermaidFiles() {
		return mermaidFiles;
	}

	/** Ensures: the dialogs of the main window, or null before initGUI. */
	public SwingDialogs getDialogs() {
		return dialogs;
	}

	public JTabbedPane getDiagramtabs() {
		return diagramtabs;
	}

	public JComboBox getZoomComboBox() {
		return zoomComboBox;
	}

	public ZoomListener getZoomListener() {
		return zoomListener;
	}

	public JTextField getSearchField() {
		return searchField;
	}

	public JFrame initSwingGui(MenuBuilder menuBuilder) {
		JFrame mainFrame = new JFrame();
		mainFrame.addWindowFocusListener(new UmletWindowFocusListener());
		mainFrame.addKeyListener(new GUIListener());
		mainFrame.addKeyListener(new SearchKeyListener());
		mainFrame.addWindowListener(new SwingWindowListener());
		mainFrame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE); // closing is handled in the StandaloneGUI.closeWindow() callback (fix for issue #250)
		mainFrame.setBounds(Config.getInstance().getProgram_location().x, Config.getInstance().getProgram_location().y, Config.getInstance().getProgram_size().width, Config.getInstance().getProgram_size().height);
		mainFrame.setTitle(StandaloneGUI.APPLICATION_NAME);

		setImage(mainFrame);

		if (Config.getInstance().isStart_maximized()) {
			// If Main starts maximized we set fixed bounds and must set the frame visible
			// now to avoid a bug where the right sidebar doesn't have the correct size
			mainFrame.setExtendedState(mainFrame.getExtendedState() | Frame.MAXIMIZED_BOTH);
			mainFrame.setVisible(true);
		}

		JPanel diagramTabPanel = createDiagramTabPanel();
		codeEditorPanel = new CodeEditorPanel();
		// easy-uml: .mmd 저장·열기·PNG/JPG 내보내기. 메뉴가 이 컨트롤러를 쓰므로 메뉴보다 먼저 만든다.
		dialogs = new SwingDialogs(mainFrame);
		mermaidFiles = new MermaidFileController(codeEditorPanel, new UmletTabs(diagramtabs), dialogs);
		mainFrame.setJMenuBar(menuBuilder.createMenu(createSearchPanel(), createZoomPanel(), createMailButton(), mermaidFiles));

		final int codePaneWidth = Config.getInstance().getCode_split_position();
		int mainDividerLoc = Math.min(mainFrame.getSize().width - Math.min(codePaneWidth, mainFrame.getSize().width) - 220, Config.getInstance().getMain_split_position());
		mainDividerLoc = Math.max(Constants.MIN_MAIN_SPLITPANEL_SIZE, mainDividerLoc);
		JSplitPane baseSplitPane = initBase(diagramTabPanel, mainDividerLoc);
		// 기존 코드가 참조하는 패널은 만들되 캔버스만 창에 붙인다.
		baseSplitPane.setBottomComponent(diagramTabPanel);
		diagramTabPanel.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent event) {
				DiagramHandler handler = CurrentDiagram.getInstance().getDiagramHandler();
				if (handler != null) {
					handler.getDrawPanel().updatePanelAndScrollbars();
				}
			}
		});
		SwingUtilities.invokeLater(() -> codeEditorPanel.connectTabs(diagramtabs));
		mainFrame.add(createCodeSplitPane(codeEditorPanel, baseSplitPane));

		ToolTipManager.sharedInstance().setInitialDelay(100);
		mainFrame.setVisible(true);

		return mainFrame;
	}

	/**
	 * Requires: EDT && editor != null && canvas != null
	 * Ensures: result는 저장한 코드창 위치(Swing px)로 시작하고, 이후 위치 변경을 Config에 기록한다.
	 * Effects: 분할 창을 만들고 위치 변경 감지를 등록한다. 디스크 저장은 기존 ConfigHandler.saveConfig가 맡는다.
	 */
	public static JSplitPane createCodeSplitPane(CodeEditorPanel editor, Component canvas) {
		JSplitPane split = CodeEditorPanel.besideCanvas(editor, canvas, Config.getInstance().getCode_split_position());
		split.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY,
				event -> Config.getInstance().setCode_split_position((Integer) event.getNewValue()));
		return split;
	}

	/**
	 * set several image sizes of umlet_logo*.png
	 */
	private void setImage(JFrame mainFrame) {
		ArrayList<BufferedImage> images = new ArrayList<BufferedImage>();
		for (Integer i : new int[] { 16, 20, 24, 32, 40, 48, 64 }) {
			InputStream is = null;
			try {
				is = this.getClass().getClassLoader().getResourceAsStream(Program.getInstance().getProgramName().toLowerCase() + "_logo" + i + ".png");
				images.add(ImageIO.read(is));
			} catch (IOException e) {
				throw new RuntimeException("Cannot read image", e);
			} finally {
				if (is != null) {
					try {
						is.close();
					} catch (IOException e) {}
				}
			}
		}
		mainFrame.setIconImages(images);
	}

	private void createZoomComboBox() {
		zoomComboBox = new JComboBox();
		zoomComboBox.setPreferredSize(new Dimension(80, 24));
		zoomComboBox.setMinimumSize(zoomComboBox.getPreferredSize());
		zoomComboBox.setMaximumSize(zoomComboBox.getPreferredSize());
		zoomListener = new ZoomListener();
		zoomComboBox.addActionListener(zoomListener);
		zoomComboBox.addMouseWheelListener(zoomListener);
		zoomComboBox.setToolTipText("Use ± or mouse wheel to zoom");

		String[] zoomValues = Constants.zoomValueList.toArray(new String[Constants.zoomValueList.size()]);
		zoomComboBox.setModel(new DefaultComboBoxModel(zoomValues));
		zoomComboBox.setSelectedIndex(9);
	}

	public JPanel createZoomPanel() {
		createZoomComboBox();

		JPanel zoomPanel = new JPanel();
		zoomPanel.setOpaque(false);
		zoomPanel.setLayout(new BoxLayout(zoomPanel, BoxLayout.X_AXIS));
		zoomPanel.add(new JLabel("Zoom:   "));
		zoomPanel.add(zoomComboBox);
		zoomPanel.add(Box.createRigidArea(new Dimension(20, 0)));
		return zoomPanel;
	}

	private void createSearchField() {
		searchField = new JTextField(10);
		searchField.setMinimumSize(searchField.getPreferredSize());
		searchField.setMaximumSize(searchField.getPreferredSize());
		searchField.addKeyListener(new SearchListener());
	}

	public JPanel createSearchPanel() {
		createSearchField();

		JPanel searchPanel = new JPanel();
		searchPanel.setOpaque(false);
		searchPanel.setLayout(new BoxLayout(searchPanel, BoxLayout.X_AXIS));
		searchPanel.add(Box.createRigidArea(new Dimension(50, 0)));
		searchPanel.add(new JLabel("Search:   "));
		searchPanel.add(searchField);
		searchPanel.add(Box.createRigidArea(new Dimension(20, 0)));
		return searchPanel;
	}

	@SuppressWarnings("unused")
	public JPanel createDiagramTabPanel() {
		JPanel diagramspanel = new JPanel();
		new FileDrop(diagramspanel, new FileDropListener()); // enable drag&drop from desktop into diagrampanel

		diagramtabs = new JTabbedPane();
		diagramtabs.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
		diagramspanel.setLayout(new GridLayout(1, 1));
		diagramspanel.add(diagramtabs);

		return diagramspanel;
	}

	public JToggleButton createMailButton() {
		mailButton = new JToggleButton("Mail diagram");
		mailButton.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				setMailPanelEnabled(!getMailPanel().isVisible());
			}
		});
		return mailButton;
	}

	@Override
	public void setMailPanelEnabled(boolean enable) {
		super.setMailPanelEnabled(enable);
		mailButton.setSelected(enable);
	}
}
