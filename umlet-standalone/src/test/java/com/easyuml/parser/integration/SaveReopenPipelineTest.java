package com.easyuml.parser.integration;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.easyuml.app.MermaidFiles;
import com.easyuml.classdiagram.ClassLayout;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.sequence.SequenceLayout;
import com.easyuml.sync.LayoutComments;

/** .mmd 파일을 다시 열었을 때 원문과 변환 결과가 보존되는지 확인한다. */
public class SaveReopenPipelineTest {

	private static final String CLASS = "01-class-basic";
	private static final String SEQUENCE = "07-seq-blocks";

	private static NodeMermaidParser parser;
	private static Map<String, String[]> examples;

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	@BeforeClass
	public static void setUp() {
		Assume.assumeTrue("진짜 파서를 쓸 수 없어 건너뛴다(node가 없거나 mermaid-bridge에서 npm ci, npm run build:grammar를 하지 않았다)",
				PipelineSupport.nodeReady());
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		parser = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void tearDown() {
		if (parser != null) {
			parser.close();
		}
	}

	@Test
	public void classTextSurvivesSaveAndReopen() throws IOException {
		String text = examples.get(CLASS)[0];
		ClassLayout first = PipelineSupport.draw(parser, text, null);
		Path file = temporaryFolder.getRoot().toPath().resolve("class.mmd");

		MermaidFiles.write(file, text);
		String reopened = MermaidFiles.read(file);
		assertEquals(text, reopened);
		ClassLayout second = PipelineSupport.draw(parser, reopened, null);
		assertSameElements(first.getElements(), second.getElements());
	}

	@Test
	public void movedBoxSurvivesSaveAndReopen() throws IOException {
		String text = examples.get(CLASS)[0];
		ClassLayout first = PipelineSupport.draw(parser, text, null);
		String key = first.getElements().get(0).getKey();
		assertEquals("class:Animal", key);
		String moved = LayoutComments.write(text, "Animal", new Point(400, 300));
		Path file = temporaryFolder.getRoot().toPath().resolve("moved.mmd");

		MermaidFiles.write(file, moved);
		ClassLayout reopened = PipelineSupport.draw(parser, MermaidFiles.read(file), null);
		Rectangle bounds = PipelineSupport.boundsOf(reopened, key);
		assertEquals(400, bounds.getX());
		assertEquals(300, bounds.getY());
	}

	@Test
	public void sequenceTextSurvivesSaveAndReopen() throws IOException {
		String text = examples.get(SEQUENCE)[0];
		SequenceLayout first = PipelineSupport.drawSequence(parser, text, null);
		Path file = temporaryFolder.getRoot().toPath().resolve("sequence.mmd");

		MermaidFiles.write(file, text);
		String reopened = MermaidFiles.read(file);
		assertEquals(text, reopened);
		assertEquals(first, PipelineSupport.drawSequence(parser, reopened, null));
	}

	@Test
	public void windowsLineEndingsAreNormalizedOnOpen() throws IOException {
		String text = examples.get(CLASS)[0];
		ClassLayout first = PipelineSupport.draw(parser, text, null);
		Path file = temporaryFolder.newFile("windows.mmd").toPath();
		String windowsText = "\uFEFF" + text.replace("\n", "\r\n");
		Files.write(file, windowsText.getBytes(StandardCharsets.UTF_8));

		String reopened = MermaidFiles.read(file);
		assertEquals(text, reopened);
		ClassLayout second = PipelineSupport.draw(parser, reopened, null);
		assertSameElements(first.getElements(), second.getElements());
	}

	private static void assertSameElements(List<ElementSpec> expected, List<ElementSpec> actual) {
		assertEquals(expected.size(), actual.size());
		for (int i = 0; i < expected.size(); i++) {
			ElementSpec before = expected.get(i);
			ElementSpec after = actual.get(i);
			String key = before.getKey();
			assertEquals("요소 " + i, key, after.getKey());
			assertEquals(key + " id", before.getId(), after.getId());
			assertEquals(key + " bounds", before.getBounds(), after.getBounds());
			assertEquals(key + " 패널 글", before.getPanelAttributes(), after.getPanelAttributes());
			assertEquals(key + " 추가 속성", before.getAdditionalAttributes(), after.getAdditionalAttributes());
		}
	}
}
