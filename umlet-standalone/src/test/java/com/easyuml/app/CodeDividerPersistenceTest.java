package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.awt.Dimension;
import java.awt.event.ComponentEvent;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;

import com.baselet.control.config.Config;
import com.baselet.control.config.handler.ConfigHandler;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.control.util.Path;
import com.baselet.gui.BaseGUI;
import com.baselet.standalone.gui.StandaloneGUIBuilder;

/** 실제 분할 창의 변경 → 기존 설정 파일 저장 → 새 분할 창 복원. 사용자 설정 파일은 건드리지 않는다. */
public class CodeDividerPersistenceTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();
	private final List<CodeEditorPanel> editors = new ArrayList<CodeEditorPanel>();
	private String previousConfigPath;
	private String previousUiManager;
	private String previousVersion;
	private int previousCodePosition;
	private int previousMainPosition;

	@Before
	public void initialize() {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
		Config cfg = Config.getInstance();
		previousConfigPath = System.getProperty(ConfigHandler.UMLET_CFG_PATH);
		previousUiManager = cfg.getUiManager();
		previousVersion = cfg.getProgramVersion();
		previousCodePosition = cfg.getCode_split_position();
		previousMainPosition = cfg.getMain_split_position();
		cfg.setUiManager(UIManager.getCrossPlatformLookAndFeelClassName());
		cfg.setCode_split_position(Config.DEFAULT_CODE_PANE_WIDTH);
	}

	@After
	public void restore() throws Exception {
		onEdt(() -> {
			for (CodeEditorPanel editor : editors) {
				editor.close();
			}
			Config cfg = Config.getInstance();
			cfg.setCode_split_position(previousCodePosition);
			cfg.setMain_split_position(previousMainPosition);
			cfg.setUiManager(previousUiManager);
			cfg.setProgramVersion(previousVersion);
			return null;
		});
		if (previousConfigPath == null) {
			System.clearProperty(ConfigHandler.UMLET_CFG_PATH);
		}
		else {
			System.setProperty(ConfigHandler.UMLET_CFG_PATH, previousConfigPath);
		}
	}

	@Test
	public void olderConfigStartsAt300AndKeepsTheInnerDividerSeparate() throws Exception {
		File file = writeConfig("main_split_position=613\n");
		onEdt(() -> {
			load(file);
			assertEquals(300, split().getDividerLocation());
			assertEquals(613, Config.getInstance().getMain_split_position());
			return null;
		});
	}

	@Test
	public void draggingThenSavingRestoresTheLatestWidthInANewSplitPane() throws Exception {
		File file = new File(folder.getRoot(), "umlet.cfg");
		onEdt(() -> {
			JSplitPane split = split();
			for (int position : new int[] { 460, 580 }) {
				split.setDividerLocation(position);
				assertEquals(position, Config.getInstance().getCode_split_position());
				save(file);
				assertEquals(Integer.toString(position), properties(file).getProperty("code_split_position"));
				assertEquals("613", properties(file).getProperty("main_split_position"));
				Config.getInstance().setCode_split_position(300);
				load(file);
				assertEquals(position, split().getDividerLocation());
			}
			return null;
		});
	}

	@Test
	public void collapsedEditorAlsoSurvivesSavingAndReloading() throws Exception {
		File file = new File(folder.getRoot(), "collapsed.cfg");
		onEdt(() -> {
			split().setDividerLocation(0);
			save(file);
			Config.getInstance().setCode_split_position(300);
			load(file);
			JSplitPane reopened = split();
			resize(reopened, 600);
			assertEquals(0, reopened.getDividerLocation());
			assertTrue(reopened.getRightComponent().getWidth() > 0);
			return null;
		});
	}

	@Test
	public void negativeAndMalformedSavedWidthsFallBackTo300() throws Exception {
		for (String value : new String[] { "-20", "invalid", "2147483648" }) {
			File file = writeConfig("code_split_position=" + value + "\n");
			onEdt(() -> {
				Config.getInstance().setCode_split_position(300);
				load(file);
				assertEquals(value, 300, split().getDividerLocation());
				return null;
			});
		}
	}

	@Test
	public void oversizedSavedWidthLeavesRoomForTheCanvasInASmallerWindow() throws Exception {
		onEdt(() -> {
			Config.getInstance().setCode_split_position(Integer.MAX_VALUE);
			JSplitPane split = split();
			resize(split, 600);
			assertEquals(split.getMaximumDividerLocation(), split.getDividerLocation());
			assertTrue(split.getRightComponent().getWidth() >= 180);
			assertEquals(split.getDividerLocation(), Config.getInstance().getCode_split_position());
			return null;
		});
	}

	@Test
	public void smallPositiveSavedWidthRespectsTheEditorMinimum() throws Exception {
		onEdt(() -> {
			Config.getInstance().setCode_split_position(1);
			JSplitPane split = split();
			resize(split, 900);
			assertEquals(split.getMinimumDividerLocation(), split.getDividerLocation());
			assertTrue(split.getLeftComponent().getWidth() >= 220);
			return null;
		});
	}

	@Test
	public void shrinkingAndGrowingTheWindowKeepsAValidDividerPosition() throws Exception {
		onEdt(() -> {
			Config.getInstance().setCode_split_position(580);
			JSplitPane split = split();
			for (int width : new int[] { 1000, 400, 1200, 100 }) {
				resize(split, width);
				assertTrue(split.getDividerLocation() >= 0);
				assertTrue(split.getDividerLocation() <= Math.max(0, split.getMaximumDividerLocation()));
				assertTrue(split.getRightComponent().getWidth() >= 0);
				if (width >= 400) {
					assertTrue(split.getRightComponent().getWidth() > 0);
				}
			}
			return null;
		});
	}

	private JSplitPane split() {
		CodeEditorPanel editor = new CodeEditorPanel();
		editors.add(editor);
		JPanel canvas = new JPanel();
		canvas.setMinimumSize(new Dimension(180, 0));
		return StandaloneGUIBuilder.createCodeSplitPane(editor, canvas);
	}

	private static void resize(JSplitPane split, int width) {
		split.setSize(width, 350);
		split.doLayout();
		split.dispatchEvent(new ComponentEvent(split, ComponentEvent.COMPONENT_RESIZED));
		split.doLayout();
	}

	private File writeConfig(String contents) throws Exception {
		File file = folder.newFile();
		Files.write(file.toPath(), contents.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static void load(File file) {
		System.setProperty(ConfigHandler.UMLET_CFG_PATH, file.getAbsolutePath());
		ConfigHandler.loadConfig();
	}

	private void save(File file) {
		BaseGUI gui = mock(BaseGUI.class);
		when(gui.getMainSplitPosition()).thenReturn(613);
		when(gui.getRightSplitPosition()).thenReturn(Config.getInstance().getRight_split_position());
		when(gui.getMailSplitPosition()).thenReturn(Config.getInstance().getMail_split_position());
		try (MockedStatic<Path> paths = mockStatic(Path.class)) {
			paths.when(Path::legacyConfig).thenReturn(new File(folder.getRoot(), "legacy.cfg").getAbsolutePath());
			paths.when(Path::osConformConfig).thenReturn(file.getAbsolutePath());
			ConfigHandler.saveConfig(gui);
		}
	}

	private static Properties properties(File file) throws Exception {
		Properties result = new Properties();
		try (FileInputStream input = new FileInputStream(file)) {
			result.load(input);
		}
		return result;
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeAndWait(future);
		return future.get();
	}
}
