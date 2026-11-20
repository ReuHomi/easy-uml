package com.easyuml.sequence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.baselet.element.NewGridElement;
import com.baselet.element.elementnew.ElementFactory;
import com.baselet.element.elementnew.uml.Generic;
import com.baselet.element.interfaces.DrawHandlerInterface;
import com.baselet.element.relation.Relation;
import com.baselet.element.sticking.PointDoubleIndexed;
import com.baselet.element.sticking.StickableMap;
import com.baselet.element.sticking.Stickables;
import com.easyuml.parser.model.Participant;
import com.easyuml.parser.model.SeqStatement;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.classdiagram.ElementSpec;

/**
 * 결과를 실제 UMLet 요소로 만들어, 메시지 양 끝이 몸통에 붙고 몸통을 옮기면 따라오는지 본다.
 */
public class UmletStickingTest {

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

	private static NewGridElement build(ElementSpec s) {
		NewGridElement e = s.getId() == ElementId.Relation ? new Relation() : new Generic();
		e.init(s.getBounds(), s.getPanelAttributes(), s.getAdditionalAttributes(), new HeadlessComponent(), HANDLER);
		return e;
	}

	@Test
	public void messageEndsStickToBodiesAndFollowThem() {
		for (String ex : new String[] { "06-seq-basic", "07-seq-blocks" }) {
			SequenceModel in = Examples.model(ex);
			SequenceLayout l = SequenceDiagramConverter.convert(in, null, null, Examples.FAKE);

			Map<String, NewGridElement> bodies = new HashMap<String, NewGridElement>();
			for (Participant p : in.getParticipants()) {
				bodies.put(p.getName(), build(l.find("lifeline:" + p.getName())));
			}
			for (int i = 0; i < in.getStatements().size(); i++) {
				SeqStatement s = in.getStatements().get(i);
				if (!"message".equals(s.getType())) {
					continue;
				}
				Relation rel = (Relation) build(l.find("message:" + i));
				int last = Examples.absolutePoints(l.find("message:" + i)).length - 1;

				assertTrue(ex + " message:" + i + " 시작", stuckIndexes(bodies.get(s.getFrom()), rel).contains(0));
				assertTrue(ex + " message:" + i + " 끝", stuckIndexes(bodies.get(s.getTo()), rel).contains(last));

				if (!s.getFrom().equals(s.getTo())) {
					double before = endX(rel, last);
					NewGridElement toBody = bodies.get(s.getTo());
					StickableMap map = Stickables.getStickingPointsWhichAreConnectedToStickingPolygon(toBody.generateStickingBorder(), Collections.singletonList(rel));
					toBody.setRectangleDifference(100, 0, 0, 0, true, map, false);
					assertEquals(ex + " message:" + i + " 따라옴", before + 100, endX(rel, last), 0.5);
					toBody.setRectangleDifference(-100, 0, 0, 0, true, StickableMap.EMPTY_MAP, false);
				}
			}
		}
	}

	@Test
	public void example07MessagesStayOnBodiesWithNewElementsPresent() {
		SequenceModel model = Examples.model("07-seq-blocks");
		SequenceLayout layout = SequenceDiagramConverter.convert(model, null, null, Examples.FAKE);
		Map<String, NewGridElement> elements = new HashMap<String, NewGridElement>();
		List<Relation> relations = new ArrayList<Relation>();
		for (ElementSpec spec : layout.specs) {
			NewGridElement element = HeadlessFactory.build(spec);
			elements.put(spec.getKey(), element);
			if (element instanceof Relation) {
				relations.add((Relation) element);
			}
		}

		for (int i = 0; i < model.getStatements().size(); i++) {
			SeqStatement s = model.getStatements().get(i);
			if ("message".equals(s.getType())) {
				Relation relation = (Relation) elements.get("message:" + i);
				assertAttached(elements.get("lifeline:" + s.getFrom()), relation, relations, 0);
				assertAttached(elements.get("lifeline:" + s.getTo()), relation, relations, 1);
			}
		}
	}

	private static void assertAttached(NewGridElement body, Relation relation, List<Relation> relations, int pointIndex) {
		StickableMap attached = Stickables.getStickingPointsWhichAreConnectedToStickingPolygon(body.generateStickingBorder(), relations);
		assertTrue(attached.getStickables().contains(relation));
		assertTrue(attached.getStickablePoints(relation).stream().anyMatch(point -> point.getIndex() == pointIndex));
		Rectangle bounds = body.getRealRectangle();
		double x = endX(relation, pointIndex);
		assertTrue(x == bounds.getX() || x == bounds.getX2());
	}

	private static final class HeadlessFactory extends ElementFactory {
		private static NewGridElement build(ElementSpec spec) {
			NewGridElement element = createAssociatedGridElement(spec.getId());
			element.init(spec.getBounds(), spec.getPanelAttributes(), spec.getAdditionalAttributes(), new HeadlessComponent(), HANDLER);
			element.updateModelFromText();
			return element;
		}
	}

	private static List<Integer> stuckIndexes(NewGridElement body, Relation rel) {
		StickableMap map = Stickables.getStickingPointsWhichAreConnectedToStickingPolygon(body.generateStickingBorder(), Collections.singletonList(rel));
		List<Integer> idx = new ArrayList<Integer>();
		if (map.getStickables().contains(rel)) {
			for (PointDoubleIndexed p : map.getStickablePoints(rel)) {
				idx.add(p.getIndex());
			}
		}
		return idx;
	}

	private static double endX(Relation rel, int index) {
		for (PointDoubleIndexed p : rel.getStickablePoints()) {
			if (p.getIndex() == index) {
				return rel.getRealRectangle().getX() + p.getX();
			}
		}
		throw new AssertionError("점 없음: " + index);
	}
}
