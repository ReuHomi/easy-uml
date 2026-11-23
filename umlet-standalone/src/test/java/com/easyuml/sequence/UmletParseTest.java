package com.easyuml.sequence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import org.junit.Test;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.diagram.draw.DrawHandler;
import com.baselet.diagram.draw.helper.theme.Theme;
import com.baselet.diagram.draw.helper.theme.ThemeFactory;
import com.baselet.element.NewGridElement;
import com.baselet.element.Selector;
import com.baselet.element.elementnew.uml.Frame;
import com.baselet.element.elementnew.uml.Generic;
import com.baselet.element.elementnew.uml.Note;
import com.baselet.element.interfaces.DrawHandlerInterface;
import com.baselet.element.interfaces.GridElement;
import com.baselet.element.relation.Relation;
import com.baselet.element.sticking.StickableMap;
import com.easyuml.classdiagram.ElementSpec;

/**
 * 만든 패널 글을 UMLet이 오류 없이 해석하는지 본다. 해석에 실패하면 UMLet은 drawError로 빨간 오류를 그린다.
 */
public class UmletParseTest {

	private static final String[] LINE_TYPES = { "solid_open", "dotted_open", "solid", "dotted", "solid_cross", "dotted_cross",
			"solid_point", "dotted_point", "bidirectional_solid", "bidirectional_dotted", "type_33" };

	private static final DrawHandlerInterface HANDLER = new DrawHandlerInterface() {
		@Override
		public void updatePropertyPanel() {}

		@Override
		public int getGridSize() {
			return 10;
		}

		@Override
		public StickableMap getStickableMap() {
			return StickableMap.EMPTY_MAP;
		}

		@Override
		public boolean isInitialized() {
			return true;
		}
	};

	private static final class RecordingRelation extends Relation {
		String error;

		@Override
		protected void drawError(DrawHandler drawer, String errorText) {
			error = errorText;
		}
	}

	private static final class RecordingGeneric extends Generic {
		String error;

		@Override
		protected void drawError(DrawHandler drawer, String errorText) {
			error = errorText;
		}
	}

	private static String parse(NewGridElement e, ElementSpec s) {
		e.init(s.getBounds(), s.getPanelAttributes(), s.getAdditionalAttributes(), new HeadlessComponent(), HANDLER);
		e.updateModelFromText();
		return e instanceof RecordingRelation ? ((RecordingRelation) e).error : ((RecordingGeneric) e).error;
	}

	@Test
	public void everyLineTypeParses() {
		Rectangle from = new Rectangle(50, 50, 20, 200);
		Rectangle to = new Rectangle(210, 50, 20, 200);
		for (String lineType : LINE_TYPES) {
			ElementSpec s = MessageRouter.route("message:0", from, to, false, 90, lineType, "글 bg=red");
			assertNull(lineType + " → " + s.getPanelAttributes(), parse(new RecordingRelation(), s));
		}
		ElementSpec self = MessageRouter.route("message:0", from, from, true, 90, "solid", "*자기*");
		assertNull(parse(new RecordingRelation(), self));
	}

	@Test
	public void headersAndBodiesParse() {
		for (String ex : new String[] { "06-seq-basic", "07-seq-blocks" }) {
			for (ElementSpec s : SequenceDiagramConverter.convert(Examples.model(ex), null, null, Examples.FAKE).specs) {
				NewGridElement e = s.getKey().startsWith("message:") ? new RecordingRelation() : new RecordingGeneric();
				assertNull(s.toString(), parse(e, s));
			}
		}
		ElementSpec tricky = new ElementSpec("participant:X", com.baselet.control.enums.ElementId.UMLGeneric, new Rectangle(20, 20, 80, 30),
				ParticipantTextBuilder.headerText(Examples.participant("X", "lt=oops", "actor")), "");
		assertNull(parse(new RecordingGeneric(), tricky));
	}

	@Test
	public void selectingParticipantHeadSelectsBodyAndActivation() {
		SequenceLayout layout = SequenceDiagramConverter.convert(Examples.model("07-seq-blocks"), null, null, Examples.FAKE);
		String[] keys = { "participant:A", "lifeline:A", "activation:5", "participant:B", "lifeline:B" };
		List<GridElement> elements = new ArrayList<GridElement>();
		for (String key : keys) {
			RecordingGeneric element = new RecordingGeneric();
			assertNull(key, parse(element, layout.find(key)));
			elements.add(element);
		}
		Selector selector = new Selector() {
			private final List<GridElement> selected = new ArrayList<GridElement>();

			@Override
			public List<GridElement> getSelectedElements() {
				return selected;
			}

			@Override
			public List<GridElement> getAllElements() {
				return elements;
			}
		};

		selector.selectOnly(elements.get(0));

		assertEquals(3, selector.getSelectedElements().size());
		assertEquals(new HashSet<GridElement>(elements.subList(0, 3)), new HashSet<GridElement>(selector.getSelectedElements()));
	}

	@Test
	public void settingLikeNameDoesNotColor() {
		SequenceLayout layout = SequenceDiagramConverter.convert(Examples.model(
				Arrays.asList(Examples.participant("A", "bg=red", "participant"), Examples.participant("B", "B", "participant")),
				Collections.singletonList(Examples.message("A", "B", "solid", "fg=red"))), null, null, Examples.FAKE);

		ElementSpec head = layout.find("participant:A");
		assertEquals(" bg=red", head.getPanelAttributes().split("\n")[0]);
		RecordingGeneric participant = new RecordingGeneric();
		assertNull(parse(participant, head));
		Theme theme = ThemeFactory.getCurrentTheme();
		assertEquals(theme.getColor(Theme.ColorStyle.DEFAULT_BACKGROUND),
				participant.getComponent().getDrawHandler().getBackgroundColor());

		ElementSpec message = layout.find("message:0");
		assertEquals(" fg=red", message.getPanelAttributes().split("\n")[1]);
		RecordingRelation relation = new RecordingRelation();
		assertNull(parse(relation, message));
		assertEquals(theme.getColor(Theme.ColorStyle.DEFAULT_FOREGROUND),
				relation.getComponent().getDrawHandler().getForegroundColor());
	}

	@Test
	public void example07NewElementsParseWithExpectedLayers() {
		SequenceLayout layout = SequenceDiagramConverter.convert(Examples.model("07-seq-blocks"), null, null, Examples.FAKE);
		List<String> errors = new ArrayList<String>();
		int checked = 0;
		for (ElementSpec spec : layout.specs) {
			String key = spec.getKey();
			if (key.startsWith("participant:") || key.startsWith("lifeline:") || key.startsWith("message:")) {
				continue;
			}
			NewGridElement element;
			int layer = 1;
			switch (spec.getId()) {
				case UMLFrame:
					element = new Frame() {
						@Override
						protected void drawError(DrawHandler drawer, String text) {
							errors.add(text);
						}
					};
					layer = -1;
					break;
				case UMLNote:
					element = new Note() {
						@Override
						protected void drawError(DrawHandler drawer, String text) {
							errors.add(text);
						}
					};
					break;
				case UMLGeneric:
					element = new RecordingGeneric();
					break;
				case Relation:
					element = new RecordingRelation();
					break;
				default:
					throw new AssertionError(key);
			}
			element.init(spec.getBounds(), spec.getPanelAttributes(), spec.getAdditionalAttributes(), new HeadlessComponent(), HANDLER);
			element.updateModelFromText();
			assertTrue(key + ": " + errors, errors.isEmpty());
			if (element instanceof RecordingGeneric) {
				assertNull(key, ((RecordingGeneric) element).error);
			}
			if (element instanceof RecordingRelation) {
				assertNull(key, ((RecordingRelation) element).error);
			}
			assertEquals(key, Integer.valueOf(layer), element.getLayer());
			checked++;
		}
		assertEquals(7, checked);
	}
}
