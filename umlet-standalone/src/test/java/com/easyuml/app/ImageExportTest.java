package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.baselet.control.config.Config;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.DiagramHandler;
import com.baselet.element.interfaces.GridElement;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.ModelJson;
import com.easyuml.parser.model.ParseResult;

public class ImageExportTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private String previousUiManager;

	@Before
	public void initializeUmlet() {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
		previousUiManager = Config.getInstance().getUiManager();
		if (previousUiManager == null) {
			Config.getInstance().setUiManager(UIManager.getSystemLookAndFeelClassName());
		}
	}

	@After
	public void restore() {
		Config.getInstance().setUiManager(previousUiManager);
	}

	@Test
	public void formatFollowsTheFileExtension() {
		assertEquals(ImageExport.PNG, ImageExport.formatOf(new File("a.PNG")));
		assertEquals(ImageExport.JPG, ImageExport.formatOf(new File("a.jpg")));
		assertEquals(ImageExport.JPG, ImageExport.formatOf(new File("a.Jpeg")));
		assertNull(ImageExport.formatOf(new File("a.gif")));
		assertNull(ImageExport.formatOf(new File("png")));
		assertNull(ImageExport.formatOf(null));
		assertEquals(new File("dir/a.png"), ImageExport.withImageExtension(new File("dir/a"), ImageExport.PNG));
		assertEquals(new File("dir/a.gif.jpg"), ImageExport.withImageExtension(new File("dir/a.gif"), ImageExport.JPG));
		assertEquals(new File("dir/a.jpeg"), ImageExport.withImageExtension(new File("dir/a.jpeg"), ImageExport.PNG));
		assertEquals("diagram.jpg", ImageExport.nameForFormat("diagram.png", ImageExport.JPG));
		assertEquals("diagram.png", ImageExport.nameForFormat("diagram.JPEG", ImageExport.PNG));
		assertEquals("동물.jpg", ImageExport.nameForFormat("동물.jpg", ImageExport.JPG));
		assertEquals("diagram", ImageExport.nameForFormat("diagram", ImageExport.JPG));
		assertEquals("notes.txt", ImageExport.nameForFormat("notes.txt", ImageExport.JPG));
	}

	@Test
	public void writesTheWholeDiagramAsPngAndJpg() throws Exception {
		final ParseResult result = example("01-class-basic");
		final File png = new File(folder.getRoot(), "class.png");
		final File jpg = new File(folder.getRoot(), "class.jpg");
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			new DiagramApplier(handler).apply(result);
			GridElement chosen = handler.getDrawPanel().getGridElements().get(0);
			handler.getDrawPanel().getSelector().selectOnly(chosen); // 선택이 있어도 전체를 내보내고, 선택은 되돌린다
			ImageExport.write(handler, ImageExport.PNG, png);
			ImageExport.write(handler, ImageExport.JPG, jpg);
			assertEquals(Collections.singletonList(chosen), handler.getDrawPanel().getSelector().getSelectedElements());
			return null;
		});
		BufferedImage pngImage = ImageIO.read(png);
		BufferedImage jpgImage = ImageIO.read(jpg);
		assertNotNull(pngImage);
		assertNotNull(jpgImage);
		assertEquals(pngImage.getWidth(), jpgImage.getWidth());
		assertTrue(pngImage.getWidth() > 50 && pngImage.getHeight() > 50);
		assertEquals(2, folder.getRoot().list().length);
	}

	@Test
	public void anEmptyCanvasIsNotExported() throws Exception {
		final File png = new File(folder.getRoot(), "empty.png");
		onEdt(() -> {
			try {
				ImageExport.write(DiagramHandler.forExport(null), ImageExport.PNG, png);
				fail("빈 캔버스는 내보내지 않는다");
			} catch (IOException e) {
				assertEquals("내보낼 그림이 없습니다.", e.getMessage());
			}
			return null;
		});
		assertFalse(png.exists());
	}

	@Test(expected = IllegalStateException.class)
	public void exportRunsOnlyOnTheEdt() throws Exception {
		ImageExport.write(DiagramHandler.forExport(null), ImageExport.PNG, new File(folder.getRoot(), "x.png"));
	}

	private static ParseResult example(String name) {
		Map<String, String[]> examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		return ModelJson.parse(examples.get(name)[1]);
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeLater(future);
		return future.get(10, TimeUnit.SECONDS);
	}
}
