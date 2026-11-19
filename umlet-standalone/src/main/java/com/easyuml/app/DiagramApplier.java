package com.easyuml.app;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.constants.Constants;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.ElementFactorySwing;
import com.baselet.element.interfaces.GridElement;
import com.easyuml.classdiagram.ClassDiagramConverter;
import com.easyuml.classdiagram.ClassLayout;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.FontTextMeasurer;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.sequence.SequenceDiagramConverter;
import com.easyuml.sequence.SequenceLayout;
import com.easyuml.sync.CanvasMoves;
import com.easyuml.sync.LayoutComments;

/** Applies Mermaid conversion output to one UMLet diagram, preserving unrelated elements. */
final class DiagramApplier {

	private final DiagramHandler handler;
	private final TextMeasurer measurer = new FontTextMeasurer();
	private final Map<String, GridElement> generated = new LinkedHashMap<String, GridElement>();
	private Map<String, Point> previousComments = new LinkedHashMap<String, Point>();
	private ClassLayout previousClass;
	private SequenceLayout previousSequence;
	private final Consumer<Map<String, Point>> onBoxesMoved;
	private final MoveListener moveListener = new MoveListener();
	private Map<String, Point> shownPositions = new LinkedHashMap<String, Point>();

	DiagramApplier(DiagramHandler handler) {
		this(handler, null);
	}

	/**
	 * Requires: handler != null. onBoxesMoved may be null (moves are then only tracked).
	 * Effects: none until apply is called.
	 */
	DiagramApplier(DiagramHandler handler, Consumer<Map<String, Point>> onBoxesMoved) {
		this.handler = handler;
		this.onBoxesMoved = onBoxesMoved;
	}

	/** Marks the listener this applier adds to generated element components. */
	final class MoveListener extends MouseAdapter {
		@Override
		public void mouseReleased(MouseEvent e) {
			// UMLet's own listener finishes the drag (MoveEnd) in the same event; read positions after it.
			SwingUtilities.invokeLater(DiagramApplier.this::reportMoves);
		}
	}

	/**
	 * Requires: EDT && result != null && result.isOk() && result.kind is class or sequence
	 * Ensures: the diagram contains exactly the converted Mermaid elements plus its unrelated elements;
	 *          subsequent updates preserve the displayed positions of existing class/participant boxes.
	 * Effects: creates, replaces and repaints UMLet elements in handler on EDT; marks the diagram changed.
	 * Contract: docs/contracts/parser-invocation.md
	 */
	void apply(ParseResult result) {
		if (!SwingUtilities.isEventDispatchThread()) {
			throw new IllegalStateException("캔버스 변경은 EDT에서만 가능하다");
		}
		if (result == null || !result.isOk()) {
			throw new IllegalArgumentException("성공한 파서 결과가 필요하다");
		}

		List<ElementSpec> specs;
		ClassLayout nextClass = null;
		SequenceLayout nextSequence = null;
		Map<String, Point> comments;
		if ("class".equals(result.getKind())) {
			comments = LayoutComments.readComments(result.getClassModel().getComments());
			nextClass = ClassDiagramConverter.convert(result.getClassModel(), fixedPositions("class:", comments), previousClass, measurer);
			specs = nextClass.getElements();
		}
		else if ("sequence".equals(result.getKind())) {
			comments = LayoutComments.readComments(result.getSequenceModel().getComments());
			nextSequence = SequenceDiagramConverter.convert(result.getSequenceModel(), fixedPositions("participant:", comments), previousSequence, measurer);
			specs = nextSequence.specs;
		}
		else {
			throw new IllegalArgumentException("지원하지 않는 다이어그램 종류: " + result.getKind());
		}

		DrawPanel panel = handler.getDrawPanel();
		java.awt.Point origin = panel.getOriginAtDefaultZoom();
		Map<String, GridElement> next = new LinkedHashMap<String, GridElement>();
		List<GridElement> elements = new ArrayList<GridElement>();
		for (ElementSpec spec : specs) {
			Rectangle bounds = spec.getBounds();
			Rectangle local = new Rectangle(bounds.getX() - origin.x, bounds.getY() - origin.y,
					bounds.getWidth(), bounds.getHeight());
			GridElement element = ElementFactorySwing.create(spec.getId(), local,
					spec.getPanelAttributes(), spec.getAdditionalAttributes(), handler);
			elements.add(element);
			next.put(spec.getKey(), element);
		}
		DiagramHandler.zoomEntities(Constants.DEFAULTGRIDSIZE, handler.getGridSize(), elements);

		panel.getSelector().deselectAll();
		for (GridElement old : generated.values()) {
			if (panel.getGridElements().contains(old)) {
				panel.removeElement(old);
			}
		}
		for (GridElement element : elements) {
			panel.addElement(element);
			element.updateModelFromText();
			((java.awt.Component) element.getComponent()).addMouseListener(moveListener);
		}
		generated.clear();
		generated.putAll(next);
		shownPositions = shownBoxPositions();
		previousComments = comments;
		previousClass = nextClass;
		previousSequence = nextSequence;
		panel.updatePanelAndScrollbars();
		panel.revalidate();
		panel.repaint();
		handler.setChanged(true);
	}

	/**
	 * Purpose: finds the boxes a person moved since the last apply or report and hands them to onBoxesMoved.
	 * Requires: EDT
	 * Ensures: onBoxesMoved receives CanvasMoves.moved(previously shown, now shown) when that is not empty;
	 *          names are model names, points are box top-left at 100% zoom, absolute (layout-comment.md 2).
	 * Effects: reads live element positions; updates the remembered positions; calls onBoxesMoved at most once.
	 * Contract: docs/contracts/layout-comment.md
	 */
	void reportMoves() {
		Map<String, Point> now = shownBoxPositions();
		Map<String, Point> moved = CanvasMoves.moved(shownPositions, now);
		shownPositions = now;
		if (!moved.isEmpty() && onBoxesMoved != null) {
			onBoxesMoved.accept(Collections.unmodifiableMap(moved));
		}
	}

	/**
	 * Requires: EDT
	 * Ensures: result maps the model name of every displayed class/participant box generated by this applier
	 *          to its top-left at 100% zoom, absolute (origin compensated), in generation order.
	 * Effects: reads live element positions and the panel origin.
	 * Contract: docs/contracts/layout-comment.md
	 */
	private Map<String, Point> shownBoxPositions() {
		Map<String, Point> result = new LinkedHashMap<String, Point>();
		DrawPanel panel = handler.getDrawPanel();
		java.awt.Point origin = panel.getOriginAtDefaultZoom();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			String name = CanvasMoves.layoutName(entry.getKey());
			if (name != null && panel.getGridElements().contains(entry.getValue())) {
				Rectangle bounds = entry.getValue().getRectangle();
				result.put(name, CanvasMoves.toLayoutPoint(bounds.x, bounds.y, handler.getGridSize(), origin.x, origin.y));
			}
		}
		return result;
	}

	/**
	 * Requires: EDT; prefix is "class:" or "participant:"
	 * Ensures: result maps currently displayed box names to absolute positions at 100% zoom,
	 *          compensating for the panel's scrolling origin; missing/deleted elements are omitted.
	 * Effects: reads the live positions of the elements generated by this applier.
	 */
	private Map<String, Point> fixedPositions(String prefix, Map<String, Point> comments) {
		Map<String, Point> fixed = new LinkedHashMap<String, Point>(comments);
		DrawPanel panel = handler.getDrawPanel();
		java.awt.Point origin = panel.getOriginAtDefaultZoom();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			if (entry.getKey().startsWith(prefix) && panel.getGridElements().contains(entry.getValue())) {
				String name = entry.getKey().substring(prefix.length());
				Point comment = comments.get(name);
				if (comment != null && !samePosition(comment, previousComments.get(name))) {
					continue;
				}
				Rectangle bounds = entry.getValue().getRectangle();
				fixed.put(name, CanvasMoves.toLayoutPoint(bounds.x, bounds.y, handler.getGridSize(), origin.x, origin.y));
			}
		}
		return fixed;
	}

	private boolean samePosition(Point first, Point second) {
		return first != null && second != null && first.getX() == second.getX() && first.getY() == second.getY();
	}
}
