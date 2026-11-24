package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.config.Config;
import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;
import com.baselet.diagram.DiagramHandler;
import com.baselet.element.interfaces.GridElement;
import com.easyuml.classdiagram.FontTextMeasurer;
import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.ModelJson;
import com.easyuml.parser.model.Comment;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.Participant;
import com.easyuml.parser.model.SeqStatement;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.sequence.SequenceDiagramConverter;
import com.easyuml.sequence.SequenceLayout;
import com.easyuml.sync.LayoutComments;

/** App → sequence 입력 구분과 실제 UMLet 캔버스의 위치 보존. */
public class SequenceLayoutInputsTest {

	private String previousUiManager;

	@Before
	public void initializeUiManager() {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
		previousUiManager = Config.getInstance().getUiManager();
		if (previousUiManager == null) {
			Config.getInstance().setUiManager(UIManager.getSystemLookAndFeelClassName());
		}
	}

	@After
	public void restoreUiManager() {
		Config.getInstance().setUiManager(previousUiManager);
	}

	@Test
	public void unannotatedCanvasPositionsArePreviousInsteadOfFixedAtHalfZoom() throws Exception {
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DiagramApplier applier = new DiagramApplier(handler);
			assertNull(applier.sequencePreviousLayout());
			ParseResult model = sequence("ping", "A", "B");
			applier.apply(model);
			handler.setGridAndZoom(5, false);
			GridElement head = handler.getDrawPanel().getGridElements().get(0);
			head.setLocation(head.getRectangle().x - 80, head.getRectangle().y + 30);
			handler.getDrawPanel().updatePanelAndScrollbars();
			Map<String, Point> shown = applier.boxPositions();
			assertTrue(applier.sequenceFixedPositions(Collections.emptyMap()).isEmpty());
			SequenceLayout previous = applier.sequencePreviousLayout();
			assertPosition(shown.get("A"), previous.find("participant:A").getBounds());
			assertPosition(shown.get("B"), previous.find("participant:B").getBounds());
			applier.apply(model);
			assertEquals(shown, applier.boxPositions());
		});
	}

	@Test
	public void editedCommentsWinAndRemovingACommentKeepsOnlyThePreviousPosition() throws Exception {
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DiagramApplier applier = new DiagramApplier(handler);
			ParseResult original = withComments(sequence("ping", "A", "B"), "%% @layout A 100 60");
			applier.apply(original);
			GridElement head = handler.getDrawPanel().getGridElements().get(0);
			head.setLocation(head.getRectangle().x + 40, head.getRectangle().y + 20);
			Point moved = applier.boxPositions().get("A");
			applier.apply(original);
			assertEquals(moved, applier.boxPositions().get("A"));
			assertEquals(Collections.singleton("A"), applier.sequenceFixedPositions(
					LayoutComments.readComments(original.getSequenceModel().getComments())).keySet());

			ParseResult edited = withComments(sequence("ping", "A", "B"), "%% @layout A 500 100", "%% @layout B 800 100");
			applier.apply(edited);
			assertEquals(new Point(500, 100), applier.boxPositions().get("A"));
			assertEquals(new Point(800, 100), applier.boxPositions().get("B"));
			applier.apply(sequence("ping", "A", "B"));
			assertTrue(applier.sequenceFixedPositions(Collections.emptyMap()).isEmpty());
			assertEquals(new Point(500, 100), applier.boxPositions().get("A"));
		});
	}

	@Test
	public void savingThenMovingWithoutACommentUpdateDoesNotSnapBack() throws Exception {
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DiagramApplier applier = new DiagramApplier(handler);
			ParseResult model = sequence("ping", "A", "B");
			applier.apply(model);
			Map<String, Point> pinned = applier.boxPositions();
			applier.rememberPinned(pinned);
			GridElement head = handler.getDrawPanel().getGridElements().get(0);
			head.setLocation(head.getRectangle().x + 40, head.getRectangle().y + 20);
			Point moved = applier.boxPositions().get("A");
			Point saved = pinned.get("A");
			applier.apply(withComments(model, "%% @layout A " + saved.getX() + " " + saved.getY()));
			assertEquals(moved, applier.boxPositions().get("A"));
		});
	}

	@Test
	public void newParticipantsAvoidPreviousHeadersAtEveryInsertionPosition() throws Exception {
		onEdt(() -> {
			for (List<String> order : Arrays.asList(Arrays.asList("C", "A", "B"), Arrays.asList("A", "C", "B"), Arrays.asList("A", "B", "C"))) {
				DiagramHandler handler = DiagramHandler.forExport(null);
				DiagramApplier applier = new DiagramApplier(handler);
				applier.apply(sequence("ping", "A", "B"));
				GridElement head = handler.getDrawPanel().getGridElements().get(0);
				head.setLocation(head.getRectangle().x + 40, head.getRectangle().y + 20);
				Map<String, Point> before = applier.boxPositions();
				applier.apply(sequence("ping", order.toArray(new String[0])));
				assertEquals(before.get("A"), applier.boxPositions().get("A"));
				assertEquals(before.get("B"), applier.boxPositions().get("B"));
				assertTrue(applier.sequenceFixedPositions(Collections.emptyMap()).isEmpty());
				SequenceLayout layout = applier.sequencePreviousLayout();
				Rectangle added = layout.find("participant:C").getBounds();
				for (String name : Arrays.asList("A", "B")) {
					Rectangle old = layout.find("participant:" + name).getBounds();
					assertTrue(order.toString(), added.x >= old.x + old.width + 40 || old.x >= added.x + added.width + 40);
				}
			}
		});
	}

	/** 현재 sequence 계약은 previous도 보존한다. 자동 간격 확대를 해결한 것으로 오인하지 않게 재현한다. */
	@Test
	public void longerMessagesStillKeepPreviousSpacingWhileFreshLayoutsExpand() throws Exception {
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(sequence("ping", "A", "B"));
			Map<String, Point> before = applier.boxPositions();
			ParseResult longer = sequence("A long message that needs much more horizontal space between the participants", "A", "B");
			applier.apply(longer);
			assertEquals(before, applier.boxPositions());
			assertTrue(applier.sequenceFixedPositions(Collections.emptyMap()).isEmpty());
			SequenceLayout fresh = SequenceDiagramConverter.convert(longer.getSequenceModel(), null, null, new FontTextMeasurer());
			assertTrue(fresh.find("participant:B").getBounds().x > before.get("B").getX());
		});
	}

	@Test
	public void switchingFromClassDoesNotUseClassPositionsAsSequenceHistory() throws Exception {
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DiagramApplier applier = new DiagramApplier(handler);
			applier.apply(ModelJson.parse(ExampleFiles.load(ExampleFiles.locateDirectory()).get("01-class-basic")[1]));
			Point pinned = applier.boxPositions().get("Animal");
			applier.rememberPinned(Collections.singletonMap("Animal", pinned));
			GridElement head = handler.getDrawPanel().getGridElements().get(0);
			head.setLocation(head.getRectangle().x + 40, head.getRectangle().y + 20);
			assertNull(applier.sequencePreviousLayout());
			applier.apply(withComments(sequence("ping", "Animal", "Dog"),
					"%% @layout Animal " + pinned.getX() + " " + pinned.getY()));
			assertEquals(pinned, applier.boxPositions().get("Animal"));
		});
	}

	@Test
	public void clearingAndRestoringCodeRetainsThePreviousLayout() throws Exception {
		onEdt(() -> {
			DiagramHandler handler = DiagramHandler.forExport(null);
			DiagramApplier applier = new DiagramApplier(handler);
			ParseResult model = sequence("ping", "A", "B");
			applier.apply(model);
			Map<String, Point> before = applier.boxPositions();
			applier.clear();
			assertTrue(applier.boxPositions().isEmpty());
			assertNotNull(applier.sequencePreviousLayout());
			applier.apply(model);
			assertEquals(before, applier.boxPositions());
		});
	}

	private static ParseResult sequence(String message, String... names) {
		List<Participant> participants = new ArrayList<Participant>();
		for (String name : names) {
			participants.add(new Participant(name, name, "participant", true, null));
		}
		SeqStatement statement = new SeqStatement("message", names[0], names[1], "solid", message, null, null, null, null, null);
		return new ParseResult(1, true, "sequence", null, null,
				new SequenceModel(participants, Collections.singletonList(statement), null, null));
	}

	private static ParseResult withComments(ParseResult base, String... lines) {
		SequenceModel model = base.getSequenceModel();
		List<Comment> comments = new ArrayList<Comment>();
		for (String line : lines) {
			comments.add(new Comment(line, null));
		}
		return new ParseResult(1, true, "sequence", null, null,
				new SequenceModel(model.getParticipants(), model.getStatements(), comments, model.getUnsupported()));
	}

	private static void assertPosition(Point expected, Rectangle bounds) {
		assertEquals(expected.getX(), bounds.x);
		assertEquals(expected.getY(), bounds.y);
	}

	private static void onEdt(Runnable task) throws Exception {
		FutureTask<Void> future = new FutureTask<Void>(task, null);
		SwingUtilities.invokeAndWait(future);
		future.get();
	}
}
