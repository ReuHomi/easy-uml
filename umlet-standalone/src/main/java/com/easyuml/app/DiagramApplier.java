package com.easyuml.app;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import javax.swing.SwingUtilities;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.constants.Constants;
import com.baselet.diagram.DiagramHandler;
import com.baselet.diagram.DrawPanel;
import com.baselet.element.ElementFactorySwing;
import com.baselet.element.interfaces.GridElement;
import com.baselet.gui.BaseGUI;
import com.baselet.gui.CurrentGui;
import com.easyuml.classdiagram.ClassDiagramConverter;
import com.easyuml.classdiagram.ClassLayout;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.FontTextMeasurer;
import com.easyuml.classdiagram.RelationRoute;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.Relation;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.parser.model.StyleRule;
import com.easyuml.sequence.SequenceDiagramConverter;
import com.easyuml.sequence.SequenceLayout;
import com.easyuml.sync.BoxComments;
import com.easyuml.sync.BoxLook;
import com.easyuml.sync.CanvasMoves;
import com.easyuml.sync.CanvasStyles;
import com.easyuml.sync.LayoutComments;
import com.easyuml.sync.RelationIds;
import com.easyuml.sync.RouteComments;
import com.easyuml.sync.SequenceStyles;

/** Applies Mermaid conversion output to one UMLet diagram, preserving unrelated elements. */
final class DiagramApplier {

	private final DiagramHandler handler;
	private final TextMeasurer measurer = new FontTextMeasurer();
	private final Map<String, GridElement> generated = new LinkedHashMap<String, GridElement>();
	private Map<String, Point> previousComments = new LinkedHashMap<String, Point>();
	private ClassLayout previousClass;
	private SequenceLayout previousSequence;
	private final MoveSink onBoxesMoved;
	private final MoveListener moveListener = new MoveListener();
	private Map<String, Point> shownPositions = new LinkedHashMap<String, Point>();
	/** 마지막 명령 뒤의 상자 위치(shownBoxPositions와 같은 좌표). 명령 하나가 모든 상자를 같은 만큼 옮겼는지 보는 데 쓴다. */
	private Map<String, Point> seenPositions = new LinkedHashMap<String, Point>();
	/** What each generated element looked like when drawn: panel text, extra attributes and size at 100%. */
	private final Map<GridElement, String> drawnLooks = new IdentityHashMap<GridElement, String>();
	/** Where each generated element was drawn (100%, absolute); boxes are tracked by shownPositions instead. */
	private final Map<GridElement, Point> drawnPositions = new IdentityHashMap<GridElement, Point>();
	/** 클래스·참여자 상자 이름 → 코드에 적힌 꾸밈(크기·색·글자 크기). 그릴 때 화면 값이고, 코드에 적으면 갱신한다. */
	private Map<String, BoxLook> codeLooks = new LinkedHashMap<String, BoxLook>();
	/** 클래스 상자 이름 → 저장한 코드를 다시 열었을 때의 크기(이전 배치 없이 변환한 크기, 확대 100%). */
	private Map<String, int[]> reopenSizes = new LinkedHashMap<String, int[]>();
	/** 마지막으로 그린 코드의 색 문장. style 줄을 고칠 때 위치를 찾는 데 쓴다. */
	private List<StyleRule> drawnStyles = Collections.emptyList();
	/** 시퀀스 요소의 대상(SequenceStyles.targetOf) → 코드에 적힌 색 {bg, fg}. 그릴 때 화면 값이고, 코드에 적으면 갱신한다. 기본 색은 키가 없다. */
	private Map<String, Map<String, String>> codeColors = new LinkedHashMap<String, Map<String, String>>();
	/** 마지막으로 그린 코드의 `%% @style` 줄(SequenceStyles.read). 코드에서 뺄 색이 있는지 보는 데 쓴다. */
	private Map<String, Map<String, String>> styledColors = new LinkedHashMap<String, Map<String, String>>();
	/** 마지막으로 그린 것이 시퀀스다. */
	private boolean sequenceDrawn;
	private final StyleSink onBoxesRestyled;
	/** 생성 요소 위에서 마우스 단추를 누르고 있음. 끄는 중의 크기 변경 명령은 놓을 때 한 번에 적는다. */
	private boolean pressed;
	/** 옮겼지만 코드에 적지 못한 상자 이름(#109 B2). 그 상자의 기준 위치는 옮기기 전 그대로 두어 다음에 놓을 때 다시 적어 본다. */
	private final Set<String> unwrittenMoves = new HashSet<String>();
	/** 마지막으로 그린 클래스 모델과 글자 크기(자동 경로 계산용). 시퀀스면 null. */
	private ClassModel drawnModel;
	private Map<String, Integer> drawnFonts = Collections.emptyMap();
	/** 관계 index → 관계 ID(RelationIds). lollipop 관계는 없다. */
	private Map<Integer, String> relationIds = new LinkedHashMap<Integer, String>();
	/** 코드에 `%% @route` 줄이 있는 관계 ID. */
	private Set<String> routedIds = new HashSet<String>();
	/** 관계 index → 코드에 적힌(그릴 때 화면의) 경로. 끝점은 변·거리, 꺾임점은 절대 좌표. */
	private Map<Integer, RelationRoute> drawnRoutes = new LinkedHashMap<Integer, RelationRoute>();
	private final RouteSink onRoutesChanged;
	/** handler controller에 단 listener. dispose에서 뗀다. */
	private final Runnable commandListener;
	/** 오른쪽 단추 메뉴(RouteMenu)가 캔버스로 applier를 찾는다. */
	private static final Map<DiagramHandler, DiagramApplier> APPLIERS = new WeakHashMap<DiagramHandler, DiagramApplier>();

	/** 캔버스에서 옮긴 상자 위치를 코드에 적는 쪽(app 호출부). */
	interface MoveSink {
		/**
		 * Requires: EDT && moves가 비어 있지 않음 && 키는 모델 이름, 값은 상자 왼쪽 위(확대 100%, 원점 보정한 절대 px)
		 * Ensures:  result == 모든 이동이 코드에 있음(%% @layout). 적지 못했으면 false
		 */
		boolean write(Map<String, Point> moves);
	}

	/** 캔버스에서 바꾼 연결선 경로를 코드에 적는 쪽(app 호출부). */
	interface RouteSink {
		/**
		 * Requires: EDT && edits가 비어 있지 않음 && 키는 RelationIds 형식, 값 null은 자동 경로로 되돌림
		 * Ensures:  result == 코드에 적었는가(RouteComments.writeAll)
		 */
		boolean write(Map<String, RelationRoute> edits);
	}

	/** 캔버스에서 바꾼 꾸밈을 코드에 적는 쪽(app 호출부). */
	interface StyleSink {
		/**
		 * Requires: EDT && edits가 비어 있지 않음 && styles는 마지막으로 그린 코드의 색 문장
		 * Ensures:  result == 코드에 적지 못한 (이름 → 꾸밈). 모두 적었으면 빈 맵
		 */
		Map<String, Set<BoxLook.Aspect>> write(CanvasStyles.Edits edits, List<StyleRule> styles);
	}

	DiagramApplier(DiagramHandler handler) {
		this(handler, null);
	}

	/**
	 * Requires: handler != null. onBoxesMoved may be null (moves are then only tracked).
	 * Effects: none until apply is called.
	 */
	DiagramApplier(DiagramHandler handler, MoveSink onBoxesMoved) {
		this(handler, onBoxesMoved, null);
	}

	/**
	 * Requires: handler != null. onBoxesMoved, onBoxesRestyled may be null (changes are then only tracked).
	 * Effects: handler의 명령 실행·되돌리기 뒤 reportStyles를 부르도록 등록한다(마우스를 누르고 있지 않을 때, EDT 다음 차례).
	 */
	DiagramApplier(DiagramHandler handler, MoveSink onBoxesMoved, StyleSink onBoxesRestyled) {
		this(handler, onBoxesMoved, onBoxesRestyled, null);
	}

	/**
	 * Requires: handler != null. 세 콜백은 null 가능(그러면 바뀐 것을 기억만 한다).
	 * Effects: handler의 명령 실행·되돌리기 뒤 reportStyles·reportRoutes를 부르도록 등록한다(마우스를 누르고 있지 않을 때, EDT 다음 차례).
	 *          RouteMenu가 찾을 수 있게 handler → this를 기억한다.
	 */
	DiagramApplier(DiagramHandler handler, MoveSink onBoxesMoved, StyleSink onBoxesRestyled, RouteSink onRoutesChanged) {
		this.handler = handler;
		this.onBoxesMoved = onBoxesMoved;
		this.onBoxesRestyled = onBoxesRestyled;
		this.onRoutesChanged = onRoutesChanged;
		commandListener = () -> {
			if (!pressed) {
				// 빈 곳 끌기(화면 이동)는 모든 요소를 같은 만큼 옮기는 명령이다. 상자 이동으로 보지 않게 기준 위치도 같이 옮긴다
				absorbWholeMove();
				// 색·글자 크기 메뉴, 되돌리기 등. 명령이 끝난 뒤 화면 값을 읽는다
				SwingUtilities.invokeLater(() -> {
					reportStyles();
					reportRoutes(null);
				});
			}
		};
		handler.getController().addCommandListener(commandListener);
		synchronized (APPLIERS) {
			APPLIERS.put(handler, this);
		}
	}

	/**
	 * Purpose:  탭을 닫을 때 부른다. 등록부(APPLIERS)의 값인 이 applier가 handler를 강하게 잡고 있어서,
	 *           빼지 않으면 WeakHashMap 키가 풀리지 않아 닫은 캔버스 전체가 메모리에 남는다(이슈 #110 B3).
	 * Requires: EDT
	 * Ensures:  of(handler) != this && handler의 command listener 목록에 이 applier의 listener가 없다.
	 *           같은 handler에 더 나중에 만든 applier가 있으면 그 등록은 그대로 둔다. 두 번 불러도 된다.
	 * Effects:  APPLIERS와 handler controller의 listener 목록을 바꾼다. 캔버스와 코드는 바꾸지 않는다.
	 */
	void dispose() {
		handler.getController().removeCommandListener(commandListener);
		synchronized (APPLIERS) {
			if (APPLIERS.get(handler) == this) {
				APPLIERS.remove(handler);
			}
		}
	}

	/** Ensures: handler에 마지막으로 만든 applier, 없으면 null */
	static DiagramApplier of(DiagramHandler handler) {
		synchronized (APPLIERS) {
			return APPLIERS.get(handler);
		}
	}

	/**
	 * Purpose:  빈 곳을 끌어 캔버스 전체를 옮긴 것(UMLet은 모든 요소를 같은 만큼 옮기는 명령으로 한다)을 상자 이동으로 세지 않는다(#109 A10).
	 *           그러지 않으면 그 뒤 상자를 클릭만 해도 reportMoves가 모든 상자를 옮긴 것으로 보고 @layout을 적는다.
	 * Requires: EDT && 명령 하나가 막 끝났고 생성 요소 위에서 마우스를 누르고 있지 않음
	 * Ensures:  d == wholeShift(seenPositions, 지금 위치)가 있으면 shownPositions의 모든 위치가 d만큼 옮겨진다.
	 *           seenPositions == 지금 위치(확대 100%, 원점 보정한 절대 px)
	 * Effects:  캔버스를 읽고 seenPositions·shownPositions를 바꾼다. 코드는 바꾸지 않는다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	private void absorbWholeMove() {
		Map<String, Point> now = shownBoxPositions();
		Point shift = wholeShift(seenPositions, now);
		seenPositions = now;
		if (shift == null) {
			return;
		}
		Map<String, Point> shifted = new LinkedHashMap<String, Point>();
		for (Map.Entry<String, Point> entry : shownPositions.entrySet()) {
			Point p = entry.getValue();
			shifted.put(entry.getKey(), new Point(p.getX() + shift.getX(), p.getY() + shift.getY()));
		}
		shownPositions = shifted;
	}

	/**
	 * Requires: before, after는 이름 → 상자 위치(같은 좌표 기준)
	 * Ensures:  before와 after의 이름이 같고 비어 있지 않으며 모든 상자가 같은 (dx, dy) != (0, 0)만큼 움직였으면 result == (dx, dy),
	 *           그 밖에는 null
	 * Effects:  없음
	 */
	static Point wholeShift(Map<String, Point> before, Map<String, Point> after) {
		if (after.isEmpty() || !before.keySet().equals(after.keySet())) {
			return null;
		}
		Point shift = null;
		for (Map.Entry<String, Point> entry : after.entrySet()) {
			Point old = before.get(entry.getKey());
			Point d = new Point(entry.getValue().getX() - old.getX(), entry.getValue().getY() - old.getY());
			if (shift == null) {
				shift = d;
			}
			else if (shift.getX() != d.getX() || shift.getY() != d.getY()) {
				return null;
			}
		}
		return shift.getX() == 0 && shift.getY() == 0 ? null : shift;
	}

	/** Marks the listener this applier adds to generated element components. */
	final class MoveListener extends MouseAdapter {
		@Override
		public void mousePressed(MouseEvent e) {
			pressed = true;
		}

		@Override
		public void mouseReleased(MouseEvent e) {
			pressed = false;
			Object source = e == null ? null : e.getSource();
			// UMLet's own listener finishes the drag (MoveEnd) in the same event; read positions after it.
			// 크기·색을 먼저 적는다: style 줄 위치는 마지막으로 해석한 글 기준이라 @layout 줄을 더하기 전이어야 한다.
			SwingUtilities.invokeLater(() -> {
				reportStyles();
				reportRoutes(source);
				reportMoves();
				seenPositions = shownBoxPositions(); // 끈 상자는 reportMoves가 적었다. 다음 명령의 화면 이동 판정 기준
			});
		}
	}

	/**
	 * Requires: EDT && result != null && result.isOk() && result.kind is class or sequence
	 * Ensures: the diagram contains exactly the converted Mermaid elements plus its unrelated elements;
	 *          subsequent updates preserve the displayed positions of existing class/participant boxes;
	 *          a class relation with the same ID keeps its canvas fontsize/fg if the new element has none;
	 *          !handler.getController().isUndoable() (earlier commands point at replaced elements).
	 * Effects: creates, replaces and repaints UMLet elements in handler on EDT; clears the undo history;
	 *          marks the diagram changed.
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
		Map<String, int[]> nextReopenSizes = new LinkedHashMap<String, int[]>();
		List<StyleRule> styles = Collections.emptyList();
		ClassModel nextModel = null;
		Map<String, Integer> nextFonts = Collections.emptyMap();
		Map<Integer, String> nextIds = new LinkedHashMap<Integer, String>();
		Set<String> nextRouted = new HashSet<String>();
		Map<String, Map<String, String>> nextStyled = new LinkedHashMap<String, Map<String, String>>();
		if ("class".equals(result.getKind())) {
			ClassModel model = result.getClassModel();
			comments = LayoutComments.readComments(model.getComments());
			Map<String, int[]> sizes = BoxComments.readSizes(model.getComments());
			Map<String, Integer> fonts = BoxComments.readFonts(model.getComments());
			nextIds = RelationIds.of(model.getRelations());
			Map<String, RelationRoute> routeLines = RouteComments.read(model.getComments());
			Map<Integer, RelationRoute> routes = new LinkedHashMap<Integer, RelationRoute>();
			for (Map.Entry<Integer, String> id : nextIds.entrySet()) {
				if (routeLines.containsKey(id.getValue())) {
					routes.put(id.getKey(), routeLines.get(id.getValue()));
					nextRouted.add(id.getValue());
				}
			}
			nextModel = model;
			nextFonts = fonts;
			nextClass = ClassDiagramConverter.convert(model, fixedPositions("class:", comments), sizes, fonts, routes, previousClass, measurer);
			specs = nextClass.getElements();
			for (ElementSpec spec : ClassDiagramConverter.convert(model, null, sizes, fonts, null, measurer).getElements()) {
				String name = CanvasMoves.layoutName(spec.getKey());
				if (name != null) {
					nextReopenSizes.put(name, new int[] { spec.getBounds().getWidth(), spec.getBounds().getHeight() });
				}
			}
			styles = model.getStyles();
		}
		else if ("sequence".equals(result.getKind())) {
			SequenceModel model = result.getSequenceModel();
			comments = LayoutComments.readComments(model.getComments());
			nextStyled = SequenceStyles.read(model.getComments());
			nextSequence = SequenceDiagramConverter.convert(model, sequenceFixedPositions(comments),
					BoxComments.readSizes(model.getComments()), BoxComments.readFonts(model.getComments()), SequenceStyles.byKey(nextStyled),
					sequencePreviousLayout(), measurer);
			specs = nextSequence.specs;
		}
		else {
			throw new IllegalArgumentException("지원하지 않는 다이어그램 종류: " + result.getKind());
		}

		DrawPanel panel = handler.getDrawPanel();
		// 같은 관계의 글자 크기·전경색은 코드에 적지 않아도 편집 중에는 보존한다.
		Map<String, String> relationFonts = new LinkedHashMap<String, String>();
		Map<String, String> relationColors = new LinkedHashMap<String, String>();
		for (Map.Entry<Integer, String> id : relationIds.entrySet()) {
			GridElement old = generated.get("relation:" + id.getKey());
			if (old != null && panel.getGridElements().contains(old)) {
				String font = old.getSetting("fontsize");
				if (font != null) {
					relationFonts.put(id.getValue(), font);
				}
				String color = old.getSetting("fg");
				if (color != null) {
					relationColors.put(id.getValue(), color);
				}
			}
		}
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
		drawnLooks.clear();
		drawnPositions.clear();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			drawnLooks.put(entry.getValue(), look(entry.getKey(), entry.getValue()));
			drawnPositions.put(entry.getValue(), position(entry.getValue()));
		}
		for (Map.Entry<Integer, String> id : nextIds.entrySet()) {
			GridElement element = next.get("relation:" + id.getKey());
			String font = relationFonts.get(id.getValue());
			if (element != null && font != null && element.getSetting("fontsize") == null) {
				element.setPanelAttributes(element.getPanelAttributes() + "\nfontsize=" + font);
			}
			String color = relationColors.get(id.getValue());
			if (element != null && color != null && element.getSetting("fg") == null) {
				element.setPanelAttributes(element.getPanelAttributes() + "\nfg=" + color);
			}
		}
		shownPositions = shownBoxPositions();
		seenPositions = shownPositions;
		codeLooks = shownBoxLooks();
		sequenceDrawn = nextSequence != null;
		styledColors = nextStyled;
		codeColors = shownColors();
		reopenSizes = nextReopenSizes;
		drawnStyles = styles;
		drawnModel = nextModel;
		drawnFonts = nextFonts;
		relationIds = nextIds;
		routedIds = nextRouted;
		drawnRoutes = shownRoutes();
		unwrittenMoves.clear(); // 다시 그려도 화면 위치는 그대로이고, 저장할 때 모두 적는다
		previousComments = comments;
		previousClass = nextClass;
		previousSequence = nextSequence;
		clearHistory();
		panel.updatePanelAndScrollbars();
		panel.revalidate();
		panel.repaint();
		handler.setChanged(true);
	}

	/**
	 * Purpose:  비운 탭에 다른 파일을 열 때 부른다. clear는 같은 다이어그램을 되살릴 때 같은 자리에 그리려고 이전 배치를 남기는데,
	 *           다른 파일이면 그 배치가 같은 이름 상자의 위치로 쓰인다(이슈 #110 B5).
	 * Requires: EDT
	 * Ensures:  previousClass == null && previousSequence == null && previousComments가 비어 있다.
	 *           그래서 다음 apply는 코드의 @layout 줄과 지금 캔버스에 있는 생성 요소만으로 위치를 정한다.
	 * Effects:  이전 배치 기록만 지운다. 캔버스와 코드는 바꾸지 않는다.
	 */
	void forgetLayout() {
		previousComments = new LinkedHashMap<String, Point>();
		previousClass = null;
		previousSequence = null;
	}

	/**
	 * Purpose: 코드창을 비우면 캔버스도 비운다. 저장한 빈 코드를 다시 열었을 때와 같은 그림이 되게 한다.
	 * Requires: EDT
	 * Ensures: 이 applier가 만든 요소가 캔버스에 없다 && 손으로 넣은 요소는 그대로다
	 *          && !handler.getController().isUndoable().
	 *          이전 배치(previousClass·previousSequence·previousComments)는 남겨, 코드를 되살리면 같은 자리에 그린다.
	 * Effects: 캔버스 요소를 지우고 다시 그린다. 되돌리기 기록을 비우고 다이어그램을 바뀜으로 표시한다.
	 */
	void clear() {
		if (!SwingUtilities.isEventDispatchThread()) {
			throw new IllegalStateException("캔버스 변경은 EDT에서만 가능하다");
		}
		DrawPanel panel = handler.getDrawPanel();
		panel.getSelector().deselectAll();
		for (GridElement old : generated.values()) {
			if (panel.getGridElements().contains(old)) {
				panel.removeElement(old);
			}
		}
		generated.clear();
		unwrittenMoves.clear();
		drawnLooks.clear();
		drawnPositions.clear();
		shownPositions = new LinkedHashMap<String, Point>();
		seenPositions = shownPositions;
		codeLooks = new LinkedHashMap<String, BoxLook>();
		codeColors = new LinkedHashMap<String, Map<String, String>>();
		styledColors = new LinkedHashMap<String, Map<String, String>>();
		sequenceDrawn = false;
		reopenSizes = new LinkedHashMap<String, int[]>();
		drawnStyles = Collections.emptyList();
		drawnModel = null;
		relationIds = new LinkedHashMap<Integer, String>();
		routedIds = new HashSet<String>();
		drawnRoutes = new LinkedHashMap<Integer, RelationRoute>();
		clearHistory();
		panel.updatePanelAndScrollbars();
		panel.revalidate();
		panel.repaint();
		handler.setChanged(true);
	}

	/**
	 * Purpose:  .mmd에 들어가지 않는 캔버스 편집이 있는지 본다. 닫을 때 말없이 버리지 않기 위해 쓴다.
	 *           클래스·참여자 상자를 마우스로 옮긴 것은 B가 코드의 %% @layout으로 옮기므로(reportMoves) 세지 않는다.
	 * Requires: EDT
	 * Ensures:  result == (캔버스에 이 applier가 만들지 않은 요소가 있음)
	 *           || (만든 요소 중 캔버스에서 지워진 것이 있음)
	 *           || (만든 요소 중 패널 글·추가 속성(선 꺾임)·크기가 그릴 때와 다름. 단 클래스 상자의 크기·bg·fg·fontsize와
	 *               참여자 머리 상자의 크기·fontsize는 여기서 빼고, 코드에 적힌 꾸밈(codeLooks)과 다를 때만 센다)
	 *           || (요소끼리의 상대 위치가 달라짐: 클래스·참여자 상자는 마지막으로 코드에 알린 위치, 선·메시지 등은 그릴 때 위치와 비교해
	 *               모든 요소가 같은 (dx, dy)만큼 움직인 것이 아님. 예: 방향키로 상자 하나 이동)
	 *           모든 요소가 함께 같은 만큼 움직인 것(빈 곳을 끌어 화면 이동, Ctrl+휠 확대 뒤 UMLet이 전체를 옮김)은 그림이 같으므로 세지 않는다.
	 *           그래서 생성 요소가 하나뿐이면 방향키로 옮겨도 세지 않는다(비교할 다른 요소가 없어 상대 위치가 그대로다).
	 *           크기·위치는 확대 100%, 캔버스 원점 보정한 절대 좌표로 비교한다.
	 * Effects:  캔버스 요소를 읽기만 한다.
	 */
	boolean hasCanvasOnlyEdits() {
		List<GridElement> now = handler.getDrawPanel().getGridElements();
		Map<GridElement, String> keys = new IdentityHashMap<GridElement, String>();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			keys.put(entry.getValue(), entry.getKey());
		}
		for (GridElement element : now) {
			String drawn = drawnLooks.get(element);
			if (drawn == null || !drawn.equals(look(keys.get(element), element))) {
				return true;
			}
		}
		if (!codeLooks.equals(shownBoxLooks()) || !codeColors.equals(shownColors())) {
			return true;
		}
		Map<String, Point> boxes = shownBoxPositions();
		for (String name : unwrittenMoves) {
			// 코드에 적지 못한 이동. 상자가 하나뿐이면 아래 상대 위치 비교로는 화면 이동과 구별되지 않는다(#109 B2)
			Point before = shownPositions.get(name);
			if (before == null || !before.equals(boxes.get(name))) {
				return true;
			}
		}
		for (GridElement element : drawnLooks.keySet()) {
			if (!now.contains(element)) {
				return true;
			}
		}
		Point shift = null; // 모든 요소에 공통인 이동량. 하나라도 다르면 배치가 바뀐 것이다
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			String box = CanvasMoves.layoutName(entry.getKey());
			Point before = box != null ? shownPositions.get(box) : drawnPositions.get(entry.getValue());
			Point after = box != null ? boxes.get(box) : position(entry.getValue());
			if (before == null || after == null) {
				return true;
			}
			Point moved = new Point(after.x - before.x, after.y - before.y);
			if (shift == null) {
				shift = moved;
			}
			else if (!shift.equals(moved)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Ensures: 요소의 패널 글·추가 속성·크기(확대 100%)를 이은 글. 다만 코드에 적는 꾸밈은 뺀다:
	 *          클래스 상자는 크기와 bg=·fg=·fontsize= 줄, 참여자 머리 상자는 크기와 fontsize= 줄(이것들은 codeLooks로 비교한다).
	 *          시퀀스 요소의 bg=·fg= 줄 중 코드에 적는 속성(SequenceStyles.aspectsOf)도 뺀다(codeColors로 비교한다).
	 */
	private String look(String key, GridElement element) {
		String kind = boxKind(key);
		String target = SequenceStyles.targetOf(key);
		Set<String> tracked = target == null ? Collections.<String> emptySet() : SequenceStyles.aspectsOf(target);
		if (kind == null && tracked.isEmpty()) {
			return element.getPanelAttributes() + geometryLook(element);
		}
		StringBuilder panel = new StringBuilder();
		for (String line : element.getPanelAttributes().split("\n", -1)) {
			boolean styled = kind != null && line.startsWith("fontsize=") || "class:".equals(kind) && (line.startsWith("bg=") || line.startsWith("fg="))
					|| tracked.contains(SequenceStyles.BG) && line.startsWith("bg=") || tracked.contains(SequenceStyles.FG) && line.startsWith("fg=");
			if (!styled) {
				panel.append(line).append('\n');
			}
		}
		return kind == null ? panel + geometryLook(element) : panel + "\u0000" + element.getAdditionalAttributes();
	}

	/**
	 * Purpose: Keep the geometry part of an element's appearance separate from its panel text.
	 * Requires: handler.getGridSize() > 0.
	 * Ensures: result == separator + additional attributes + separator + "widthxheight" at 100% zoom.
	 * Effects: Reads element geometry and handler zoom.
	 */
	private String geometryLook(GridElement element) {
		Rectangle bounds = element.getRectangle();
		int gridSize = handler.getGridSize();
		return "\u0000" + element.getAdditionalAttributes() + "\u0000"
				+ bounds.getWidth() * Constants.DEFAULTGRIDSIZE / gridSize + "x" + bounds.getHeight() * Constants.DEFAULTGRIDSIZE / gridSize;
	}

	/** Ensures: "class:<n>"이면 "class:", "participant:<n>"이면 "participant:", 그 밖은 null (CanvasMoves.layoutName과 같은 대상) */
	private static String boxKind(String key) {
		if (CanvasMoves.layoutName(key) == null) {
			return null;
		}
		return key.startsWith("class:") ? "class:" : "participant:";
	}

	/**
	 * Requires: EDT
	 * Ensures:  result == 화면에 있는 이 applier의 클래스·참여자 상자 이름 → 꾸밈.
	 *           크기는 확대 100% 기준 px(반올림), 클래스는 bg·fg·fontsize, 참여자는 fontsize만 읽고 색은 null
	 *           (시퀀스 요소의 색은 shownColors로 읽는다)
	 * Effects:  캔버스 요소를 읽기만 한다.
	 */
	private Map<String, BoxLook> shownBoxLooks() {
		Map<String, BoxLook> result = new LinkedHashMap<String, BoxLook>();
		DrawPanel panel = handler.getDrawPanel();
		int gridSize = handler.getGridSize();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			String name = CanvasMoves.layoutName(entry.getKey());
			GridElement element = entry.getValue();
			if (name == null || !panel.getGridElements().contains(element)) {
				continue;
			}
			Rectangle bounds = element.getRectangle();
			int width = (int) Math.round((double) bounds.getWidth() * Constants.DEFAULTGRIDSIZE / gridSize);
			int height = (int) Math.round((double) bounds.getHeight() * Constants.DEFAULTGRIDSIZE / gridSize);
			boolean isClass = entry.getKey().startsWith("class:");
			result.put(name, new BoxLook(width, height,
					isClass ? element.getSetting("bg") : null,
					isClass ? element.getSetting("fg") : null,
					element.getSetting("fontsize")));
		}
		return result;
	}

	/**
	 * Purpose:  캔버스에서 바꾼 상자 크기·색·글자 크기를 찾아 onBoxesRestyled에 넘긴다(크기 끌기, 색·글자 크기 메뉴, 되돌리기 뒤).
	 * Requires: EDT
	 * Ensures:  edits == CanvasStyles.changes(codeLooks, 지금 화면)가 비어 있지 않고 onBoxesRestyled != null이면 한 번 넘기고,
	 *           codeLooks == CanvasStyles.synced(codeLooks, 지금 화면, 적지 못한 것). 그 밖에는 바꾸지 않는다
	 * Effects:  캔버스를 읽고 onBoxesRestyled를 부른다(그 쪽이 코드를 고친다).
	 * Contract: docs/contracts/layout-comment.md
	 */
	void reportStyles() {
		if (onBoxesRestyled == null || generated.isEmpty()) {
			return;
		}
		Map<String, BoxLook> now = shownBoxLooks();
		Map<String, Map<String, String>> nowColors = shownColors();
		CanvasStyles.Edits edits = changedLooks(now, nowColors);
		if (edits.isEmpty()) {
			return;
		}
		Map<String, Set<BoxLook.Aspect>> missed = withUnwritableResets(nowColors, onBoxesRestyled.write(edits, drawnStyles));
		codeLooks = CanvasStyles.synced(codeLooks, now, missed);
		codeColors = CanvasStyles.syncedColors(codeColors, nowColors, missed);
	}

	/**
	 * Requires: now == shownBoxLooks() && nowColors == shownColors()
	 * Ensures:  시퀀스를 그렸으면 result == CanvasStyles.sequenceChanges(codeLooks, now, codeColors, nowColors),
	 *           아니면 CanvasStyles.changes(codeLooks, now)
	 * Effects:  없음
	 */
	private CanvasStyles.Edits changedLooks(Map<String, BoxLook> now, Map<String, Map<String, String>> nowColors) {
		return sequenceDrawn ? CanvasStyles.sequenceChanges(codeLooks, now, codeColors, nowColors) : CanvasStyles.changes(codeLooks, now);
	}

	/**
	 * Purpose:  변환기가 정한 색(코드에 `%% @style`로 적지 않은 색, 예: 몸통 회색)을 "기본"으로 되돌린 편집은
	 *           코드에서 뺄 값이 없어 코드로 옮길 수 없다. 그 편집을 적지 못한 것으로 센다(캔버스에만 있는 편집으로 남는다).
	 * Requires: nowColors == shownColors() && missed != null
	 * Ensures:  result ⊇ missed
	 *           && 시퀀스를 그렸고 (대상 t, 속성 p)가 codeColors에서 값이 있다가 nowColors에서 없어졌으며 styledColors[t]에 p가 없으면 result[t]에 p가 있다
	 * Effects:  없음
	 */
	private Map<String, Set<BoxLook.Aspect>> withUnwritableResets(Map<String, Map<String, String>> nowColors, Map<String, Set<BoxLook.Aspect>> missed) {
		Map<String, Set<BoxLook.Aspect>> result = new LinkedHashMap<String, Set<BoxLook.Aspect>>();
		for (Map.Entry<String, Set<BoxLook.Aspect>> entry : missed.entrySet()) {
			Set<BoxLook.Aspect> aspects = EnumSet.noneOf(BoxLook.Aspect.class);
			aspects.addAll(entry.getValue());
			result.put(entry.getKey(), aspects);
		}
		if (!sequenceDrawn) {
			return result;
		}
		for (Map.Entry<String, Map<String, String>> change : SequenceStyles.changes(codeColors, nowColors).entrySet()) {
			Map<String, String> styled = styledColors.get(change.getKey());
			for (Map.Entry<String, String> color : change.getValue().entrySet()) {
				if (color.getValue() == null && (styled == null || !styled.containsKey(color.getKey()))) {
					if (!result.containsKey(change.getKey())) {
						result.put(change.getKey(), EnumSet.noneOf(BoxLook.Aspect.class));
					}
					result.get(change.getKey()).add(SequenceStyles.BG.equals(color.getKey()) ? BoxLook.Aspect.BACKGROUND : BoxLook.Aspect.FOREGROUND);
				}
			}
		}
		return result;
	}

	/**
	 * Requires: EDT
	 * Ensures:  시퀀스를 그렸으면 result == 화면에 있는 이 applier의 요소 중 SequenceStyles.targetOf(key) != null인 것의 대상 → 색 {bg, fg}.
	 *           속성은 SequenceStyles.aspectsOf(대상)만 담고, 값이 있는 것만 담는다(기본 색은 키가 없다). 값은 패널 글의 값 그대로다.
	 *           클래스를 그렸으면 빈 맵
	 * Effects:  캔버스 요소를 읽기만 한다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	private Map<String, Map<String, String>> shownColors() {
		Map<String, Map<String, String>> result = new LinkedHashMap<String, Map<String, String>>();
		if (!sequenceDrawn) {
			return result;
		}
		DrawPanel panel = handler.getDrawPanel();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			String target = SequenceStyles.targetOf(entry.getKey());
			if (target == null || !panel.getGridElements().contains(entry.getValue())) {
				continue;
			}
			Map<String, String> colors = new LinkedHashMap<String, String>();
			for (String aspect : SequenceStyles.aspectsOf(target)) {
				String value = entry.getValue().getSetting(aspect);
				if (value != null) {
					colors.put(aspect, value);
				}
			}
			result.put(target, colors);
		}
		return result;
	}

	/**
	 * Purpose:  저장할 때 코드에 함께 적을 꾸밈. 아직 코드에 적지 않은 캔버스 편집과,
	 *           코드만으로 다시 그리면 크기가 달라질 클래스 상자(예: 멤버를 지워도 이전 너비를 지킨 상자)의 크기다.
	 * Requires: EDT
	 * Ensures:  result ⊇ CanvasStyles.changes(codeLooks, 지금 화면)
	 *           && 지금 너비·높이가 다시 열 때의 크기(reopenSizes)와 다른 클래스 상자마다 size(이름, 지금 크기)
	 * Effects:  캔버스를 읽기만 한다.
	 */
	CanvasStyles.Edits stylesToPin() {
		Map<String, BoxLook> now = shownBoxLooks();
		CanvasStyles.Edits edits = changedLooks(now, shownColors());
		for (Map.Entry<String, BoxLook> entry : now.entrySet()) {
			int[] reopen = reopenSizes.get(entry.getKey());
			BoxLook look = entry.getValue();
			if (reopen != null && (reopen[0] != look.getWidth() || reopen[1] != look.getHeight())) {
				edits.size(entry.getKey(), look.getWidth(), look.getHeight());
			}
		}
		return edits;
	}

	/**
	 * Purpose:  저장할 때 stylesToPin()을 코드에 적고도 다시 그리지 않으므로, 코드에 적힌 꾸밈을 여기서 갱신한다.
	 * Requires: EDT && stylesToPin()을 구한 뒤 캔버스가 바뀌지 않음 && missed는 CanvasStyles.write의 결과
	 * Ensures:  codeLooks == CanvasStyles.synced(codeLooks, 지금 화면, missed)
	 *           && 크기를 적은 클래스 상자는 다시 열 때 크기 == 지금 크기
	 * Effects:  codeLooks, reopenSizes를 바꾼다. 캔버스는 바꾸지 않는다.
	 */
	void rememberStyled(CanvasStyles.Edits written, Map<String, Set<BoxLook.Aspect>> missed) {
		Map<String, BoxLook> now = shownBoxLooks();
		Map<String, Map<String, String>> nowColors = shownColors();
		codeColors = CanvasStyles.syncedColors(codeColors, nowColors, withUnwritableResets(nowColors, missed));
		codeLooks = CanvasStyles.synced(codeLooks, now, missed);
		for (Map.Entry<String, Set<BoxLook.Aspect>> entry : written.aspects().entrySet()) {
			BoxLook look = now.get(entry.getKey());
			Set<BoxLook.Aspect> notWritten = missed.get(entry.getKey());
			if (look != null && entry.getValue().contains(BoxLook.Aspect.SIZE) && reopenSizes.containsKey(entry.getKey())
					&& (notWritten == null || !notWritten.contains(BoxLook.Aspect.SIZE))) {
				reopenSizes.put(entry.getKey(), new int[] { look.getWidth(), look.getHeight() });
			}
		}
	}

	/**
	 * Purpose:  캔버스에서 바꾼 연결선 경로(꺾임점, 끝점)를 찾아 onRoutesChanged에 넘긴다(#45 2단계).
	 *           상자를 옮기거나 키워서 UMLet이 붙은 끝점을 따라 옮긴 것은 선 편집으로 보지 않는다.
	 * Requires: EDT && source는 마우스를 놓은 요소의 화면 부품(모르면 null)
	 * Ensures:  routeEdits(source)가 비어 있지 않고 onRoutesChanged != null이면 한 번 넘기고, 적었으면 코드에 적힌 경로를 갱신한다.
	 *           코드에 적지 않은 선의 떨어진 끝점은 상자에 다시 붙인다.
	 * Effects:  onRoutesChanged를 부르고, 다시 붙인 선의 캔버스 위치와 비교 기준을 갱신한다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	void reportRoutes(Object source) {
		if (drawnModel == null) {
			return;
		}
		Map<Integer, RelationRoute> now = shownRoutes();
		Set<String> written = Collections.emptySet();
		if (onRoutesChanged != null) {
			Map<String, RelationRoute> edits = routeEdits(now, source);
			if (!edits.isEmpty() && onRoutesChanged.write(edits)) {
				rememberRoutes(edits, now);
				written = edits.keySet();
			}
		}
		reattachUnwrittenRoutes(now, written);
	}

	/**
	 * Purpose: Reattach detached endpoints without waiting for a redraw that may not happen.
	 * Requires: EDT; now == shownRoutes(); written contains the IDs that will redraw.
	 * Ensures: Unwritten routes with either endpoint more than 1 px off its anchor on either axis
	 *          receive both anchors (absolute, origin-compensated px at 100% zoom); bends are unchanged.
	 * Effects: Updates moved relations and their geometry baselines; repaints without changing undo history.
	 */
	private void reattachUnwrittenRoutes(Map<Integer, RelationRoute> now, Set<String> written) {
		Map<String, Rectangle> boxes = shownBoxBounds();
		boolean moved = false;
		for (Relation relation : drawnModel.getRelations()) {
			int index = relation.getIndex();
			RelationRoute route = now.get(index);
			if (route == null || written.contains(relationIds.get(index))) {
				continue;
			}
			GridElement element = generated.get("relation:" + index);
			List<Point> attached = route.points(boxes.get(relation.getFrom()), boxes.get(relation.getTo()));
			List<Point> actual = absolutePoints(element);
			int last = actual.size() - 1;
			if (withinOnePixel(actual.get(0), attached.get(0)) && withinOnePixel(actual.get(last), attached.get(last))) {
				continue;
			}
			Point base = position(element);
			String[] attributes = element.getAdditionalAttributes().split(";");
			for (int i : new int[] { 0, last }) {
				attributes[2 * i] = Integer.toString(attached.get(i).x - base.x);
				attributes[2 * i + 1] = Integer.toString(attached.get(i).y - base.y);
			}
			element.setAdditionalAttributes(String.join(";", attributes));
			element.updateModelFromText();
			drawnRoutes.put(index, route);
			rememberRelationGeometry(element);
			moved = true;
		}
		if (moved) {
			handler.getDrawPanel().repaint();
		}
	}

	/**
	 * Purpose: Ignore rounding differences when deciding whether to move an endpoint.
	 * Requires: Both points are absolute, origin-compensated px at 100% zoom.
	 * Ensures: result == (|actual.x - expected.x| <= 1 && |actual.y - expected.y| <= 1).
	 * Effects: None.
	 */
	private static boolean withinOnePixel(Point actual, Point expected) {
		return Math.abs((long) actual.x - expected.x) <= 1 && Math.abs((long) actual.y - expected.y) <= 1;
	}

	/**
	 * Purpose:  저장할 때 코드에 함께 적을 연결선 경로. reportRoutes와 같은 규칙이고, 놓은 요소는 모르는 것으로 본다.
	 * Requires: EDT
	 * Ensures:  result == routeEdits(지금 화면, null)
	 * Effects:  캔버스를 읽기만 한다.
	 */
	Map<String, RelationRoute> routesToPin() {
		return drawnModel == null ? Collections.<String, RelationRoute> emptyMap() : routeEdits(shownRoutes(), null);
	}

	/**
	 * Purpose:  저장할 때 routesToPin()을 코드에 적고도 다시 그리지 않으므로, 코드에 적힌 경로와 닫기 경고 기준을 여기서 고친다.
	 * Requires: EDT && edits는 방금 코드에 적은 routesToPin()의 결과 && 그 뒤 캔버스가 바뀌지 않음
	 * Ensures:  edits의 선은 코드에 적힌 경로 == 지금 화면 경로이고, hasCanvasOnlyEdits가 그 선의 지금 모양을 편집으로 세지 않는다
	 * Effects:  drawnRoutes·routedIds·drawnLooks·drawnPositions를 바꾼다. 캔버스는 바꾸지 않는다.
	 */
	void rememberRoutes(Map<String, RelationRoute> edits) {
		rememberRoutes(edits, shownRoutes());
	}

	private void rememberRoutes(Map<String, RelationRoute> edits, Map<Integer, RelationRoute> now) {
		for (Map.Entry<Integer, String> id : relationIds.entrySet()) {
			if (!edits.containsKey(id.getValue())) {
				continue;
			}
			if (edits.get(id.getValue()) == null) {
				routedIds.remove(id.getValue());
			}
			else {
				routedIds.add(id.getValue());
			}
			if (now.containsKey(id.getKey())) {
				drawnRoutes.put(id.getKey(), now.get(id.getKey()));
			}
			GridElement element = generated.get("relation:" + id.getKey());
			if (element != null) {
				rememberRelationGeometry(element);
			}
		}
	}

	/**
	 * Purpose: Accept the relation geometry without accepting canvas-only panel text edits.
	 * Requires: EDT; element is a relation already tracked in drawnLooks.
	 * Ensures: drawnLooks keeps its prior panel text and matches current geometry; drawnPositions[element]
	 *          is the current top-left, in absolute, origin-compensated px at 100% zoom.
	 * Effects: Updates drawnLooks and drawnPositions.
	 */
	private void rememberRelationGeometry(GridElement element) {
		String drawn = drawnLooks.get(element);
		int geometryStart = drawn.lastIndexOf('\0', drawn.lastIndexOf('\0') - 1);
		drawnLooks.put(element, drawn.substring(0, geometryStart) + geometryLook(element));
		drawnPositions.put(element, position(element));
	}

	/**
	 * Purpose:  "자동 경로로" 메뉴. 고른 선 중 코드에 경로가 적힌 선의 `%% @route` 줄을 지운다.
	 * Requires: EDT && selection != null
	 * Ensures:  hasRoute(selection)이고 onRoutesChanged != null이면 그 선들의 ID → null을 한 번 넘긴다. result == 넘겨서 적었는가
	 * Effects:  onRoutesChanged를 부른다(코드가 바뀌면 보통처럼 다시 그려 자동 경로가 된다).
	 */
	boolean resetRoutes(Collection<? extends GridElement> selection) {
		Map<String, RelationRoute> edits = new LinkedHashMap<String, RelationRoute>();
		for (String id : routedIdsOf(selection)) {
			edits.put(id, null);
		}
		if (edits.isEmpty() || onRoutesChanged == null || !onRoutesChanged.write(edits)) {
			return false;
		}
		rememberRoutes(edits, shownRoutes());
		return true;
	}

	/** Ensures: selection에 코드에 경로가 적힌 생성 관계선이 하나라도 있는가 */
	boolean hasRoute(Collection<? extends GridElement> selection) {
		return !routedIdsOf(selection).isEmpty();
	}

	private List<String> routedIdsOf(Collection<? extends GridElement> selection) {
		List<String> result = new ArrayList<String>();
		for (Map.Entry<Integer, String> id : relationIds.entrySet()) {
			GridElement element = generated.get("relation:" + id.getKey());
			if (element != null && selection.contains(element) && routedIds.contains(id.getValue())) {
				result.add(id.getValue());
			}
		}
		return result;
	}

	/**
	 * Purpose:  바뀐 선을 코드에 적을 경로로 고른다.
	 *           - 경로가 안 바뀐 선(끝점은 변·거리, 꺾임점은 절대 좌표로 비교)은 뺀다. 상자를 옮겨 붙은 끝점이 따라온 것은 안 바뀐 것이다
	 *           - 코드에 경로가 없는 선은, 그 선을 직접 끌었거나(source) 꺾임점이 바뀌었을 때만 편집으로 본다.
	 *             상자 크기를 바꿔 붙은 끝점의 거리만 바뀐 것은 자동 경로로 다시 그린다
	 *           - 지금 상자들의 자동 경로와 같으면 줄을 지우고(경로가 있던 선만), 다르면 지금 경로를 적는다
	 * Requires: EDT && now == shownRoutes()
	 * Ensures:  result의 키는 RelationIds 형식, 값 null은 줄 지우기
	 * Effects:  캔버스를 읽기만 한다.
	 */
	private Map<String, RelationRoute> routeEdits(Map<Integer, RelationRoute> now, Object source) {
		Map<String, RelationRoute> edits = new LinkedHashMap<String, RelationRoute>();
		Map<Integer, RelationRoute> auto = null;
		for (Map.Entry<Integer, RelationRoute> entry : now.entrySet()) {
			RelationRoute before = drawnRoutes.get(entry.getKey());
			RelationRoute after = entry.getValue();
			if (before == null || before.equals(after)) {
				continue;
			}
			String id = relationIds.get(entry.getKey());
			boolean routed = routedIds.contains(id);
			GridElement element = generated.get("relation:" + entry.getKey());
			boolean direct = source != null && element != null && source == element.getComponent();
			if (!routed && !direct && before.sameBends(after)) {
				continue;
			}
			if (auto == null) {
				auto = autoRoutes();
			}
			if (after.equals(auto.get(entry.getKey()))) {
				if (routed) {
					edits.put(id, null);
				}
			}
			else {
				edits.put(id, after);
			}
		}
		return edits;
	}

	/**
	 * Requires: EDT && drawnModel != null
	 * Ensures:  result == 관계 index → 지금 화면의 선 경로. 양 끝 상자의 지금 위치·크기 기준(확대 100%, 원점 보정한 절대 px).
	 *           lollipop 관계와 상자나 선이 화면에 없는 관계는 빠진다
	 * Effects:  캔버스 요소를 읽기만 한다.
	 */
	private Map<Integer, RelationRoute> shownRoutes() {
		Map<Integer, RelationRoute> result = new LinkedHashMap<Integer, RelationRoute>();
		if (drawnModel == null) {
			return result;
		}
		Map<String, Rectangle> boxes = shownBoxBounds();
		for (Relation r : drawnModel.getRelations()) {
			GridElement element = generated.get("relation:" + r.getIndex());
			if (!relationIds.containsKey(r.getIndex()) || element == null || !handler.getDrawPanel().getGridElements().contains(element)
					|| !boxes.containsKey(r.getFrom()) || !boxes.containsKey(r.getTo())) {
				continue;
			}
			result.put(r.getIndex(), RelationRoute.of(boxes.get(r.getFrom()), absolutePoints(element), boxes.get(r.getTo())));
		}
		return result;
	}

	/**
	 * Purpose:  지금 상자 위치·크기에서 코드에 경로가 없을 때 그려질 선(자동 경로).
	 * Requires: EDT && drawnModel != null
	 * Ensures:  result == 관계 index → ClassDiagramConverter.convert(모델, 지금 상자 위치, 지금 상자 크기, 글자 크기, 경로 없음)의
	 *           선을 그 변환의 상자 기준으로 RelationRoute.of 한 것
	 * Effects:  캔버스 요소를 읽기만 한다.
	 */
	private Map<Integer, RelationRoute> autoRoutes() {
		Map<String, Rectangle> boxes = shownBoxBounds();
		Map<String, Point> fixed = new LinkedHashMap<String, Point>();
		Map<String, int[]> sizes = new LinkedHashMap<String, int[]>();
		for (Map.Entry<String, Rectangle> box : boxes.entrySet()) {
			fixed.put(box.getKey(), new Point(box.getValue().getX(), box.getValue().getY()));
			sizes.put(box.getKey(), new int[] { box.getValue().getWidth(), box.getValue().getHeight() });
		}
		ClassLayout layout = ClassDiagramConverter.convert(drawnModel, fixed, sizes, drawnFonts, null, null, measurer);
		Map<Integer, RelationRoute> result = new LinkedHashMap<Integer, RelationRoute>();
		for (Relation r : drawnModel.getRelations()) {
			ElementSpec line = layout.find("relation:" + r.getIndex());
			ElementSpec from = layout.find("class:" + r.getFrom());
			ElementSpec to = layout.find("class:" + r.getTo());
			if (line != null && from != null && to != null && relationIds.containsKey(r.getIndex())) {
				result.put(r.getIndex(), RelationRoute.of(from.getBounds(), specPoints(line), to.getBounds()));
			}
		}
		return result;
	}

	/** Ensures: 선 명세의 점들(절대 px) */
	private static List<Point> specPoints(ElementSpec spec) {
		List<Point> result = new ArrayList<Point>();
		String[] parts = spec.getAdditionalAttributes().split(";");
		for (int i = 0; i + 1 < parts.length; i += 2) {
			result.add(new Point(spec.getBounds().getX() + (int) Math.round(Double.parseDouble(parts[i])),
					spec.getBounds().getY() + (int) Math.round(Double.parseDouble(parts[i + 1]))));
		}
		return result;
	}

	/**
	 * Requires: element는 이 applier가 만든 관계선
	 * Ensures:  result == 선의 점들. 확대 100%, 원점 보정한 절대 px(반올림). UMLet 점은 요소 왼쪽 위 기준 확대 100% 상대 좌표다
	 * Effects:  캔버스 요소를 읽기만 한다.
	 */
	private List<Point> absolutePoints(GridElement element) {
		Point base = position(element);
		List<Point> result = new ArrayList<Point>();
		String[] parts = element.getAdditionalAttributes().split(";");
		for (int i = 0; i + 1 < parts.length; i += 2) {
			result.add(new Point(base.getX() + (int) Math.round(Double.parseDouble(parts[i])),
					base.getY() + (int) Math.round(Double.parseDouble(parts[i + 1]))));
		}
		return result;
	}

	/**
	 * Requires: EDT
	 * Ensures:  result == 화면에 있는 이 applier의 클래스 상자 이름 → 위치·크기(확대 100%, 원점 보정한 절대 px, 반올림)
	 * Effects:  캔버스 요소를 읽기만 한다.
	 */
	private Map<String, Rectangle> shownBoxBounds() {
		Map<String, Rectangle> result = new LinkedHashMap<String, Rectangle>();
		Map<String, Point> positions = shownBoxPositions();
		int gridSize = handler.getGridSize();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			if (!entry.getKey().startsWith("class:")) {
				continue;
			}
			String name = entry.getKey().substring("class:".length());
			Point p = positions.get(name);
			if (p == null) {
				continue;
			}
			Rectangle bounds = entry.getValue().getRectangle();
			result.put(name, new Rectangle(p.getX(), p.getY(),
					(int) Math.round((double) bounds.getWidth() * Constants.DEFAULTGRIDSIZE / gridSize),
					(int) Math.round((double) bounds.getHeight() * Constants.DEFAULTGRIDSIZE / gridSize)));
		}
		return result;
	}

	/** Ensures: 마지막으로 그린 코드의 색 문장(없으면 빈 목록) */
	List<StyleRule> drawnStyles() {
		return drawnStyles;
	}

	/**
	 * Purpose:  저장이 주석 줄을 넣거나 앞 편집을 아직 해석하지 않아 style 문장 위치가 지금 글과 다를 때,
	 *           다시 그리지 않고 새로 해석한 위치만 받는다(#109 B1).
	 * Requires: EDT && styles는 지금 코드 글을 해석한 클래스 모델의 styles
	 * Ensures:  drawnStyles() == styles. 그 밖의 기준(코드에 적힌 꾸밈 등)과 캔버스는 그대로
	 * Effects:  drawnStyles를 바꾼다.
	 */
	void useStyles(List<StyleRule> styles) {
		drawnStyles = styles;
	}

	/** Ensures: 마지막으로 그린 것이 시퀀스다(색을 `%% @style` 줄로 적으므로 style 문장 위치를 쓰지 않는다). */
	boolean drawsSequence() {
		return sequenceDrawn;
	}

	/** Ensures: top-left of element at 100% zoom, absolute (origin compensated), like CanvasMoves.toLayoutPoint. */
	private Point position(GridElement element) {
		java.awt.Point origin = handler.getDrawPanel().getOriginAtDefaultZoom();
		Rectangle bounds = element.getRectangle();
		return CanvasMoves.toLayoutPoint(bounds.x, bounds.y, handler.getGridSize(), origin.x, origin.y);
	}

	/**
	 * Purpose: 요소를 명령 기록 없이 바꾸므로, 이전 명령을 되돌리면 이미 지운 요소가 다시 나타난다(PR #33 리뷰 4번).
	 * Effects: handler의 되돌리기·다시 하기 기록을 비우고, GUI가 있으면 편집 메뉴의 회색 표시를 갱신한다.
	 */
	private void clearHistory() {
		handler.getController().clear();
		BaseGUI gui = CurrentGui.getInstance().getGui();
		if (gui != null) {
			gui.updateGrayedOutMenuItems(handler);
		}
	}

	/**
	 * Purpose: finds the boxes a person moved since the last apply or report and hands them to onBoxesMoved.
	 * Requires: EDT
	 * Ensures: onBoxesMoved receives moved == CanvasMoves.moved(previously shown, now shown) when that is not empty;
	 *          names are model names, points are box top-left at 100% zoom, absolute (layout-comment.md 2).
	 *          If it wrote them (or there is no onBoxesMoved), the remembered positions become the shown positions.
	 *          If it could not (#109 B2), the moved boxes keep their previous remembered positions, so the next report
	 *          tries again, and hasCanvasOnlyEdits() counts them until they are written or the diagram is redrawn.
	 * Effects: reads live element positions; updates the remembered positions; calls onBoxesMoved at most once.
	 * Contract: docs/contracts/layout-comment.md
	 */
	void reportMoves() {
		Map<String, Point> now = shownBoxPositions();
		Map<String, Point> moved = CanvasMoves.moved(shownPositions, now);
		if (moved.isEmpty() || onBoxesMoved == null || onBoxesMoved.write(Collections.unmodifiableMap(moved))) {
			shownPositions = now;
			unwrittenMoves.removeAll(moved.keySet());
			return;
		}
		Map<String, Point> kept = new LinkedHashMap<String, Point>(now);
		for (String name : moved.keySet()) {
			kept.put(name, shownPositions.get(name));
		}
		shownPositions = kept;
		unwrittenMoves.addAll(moved.keySet());
	}

	/**
	 * Purpose:  저장할 때 화면 위치를 코드의 @layout 줄로 적고도 다시 그리지 않으므로, 적은 위치를 여기서 기억한다.
	 *           기억하지 않으면 다음 apply가 이 줄을 "사람이 코드에서 고친 위치"로 보고, 그 사이 방향키로 옮긴 상자를 되돌린다.
	 * Requires: EDT && positions는 positionsToPin()의 결과(확대 100%, 원점 보정한 절대 좌표)이고 그대로 코드에 적었음
	 * Ensures:  이후 apply에서 positions의 이름은 "직전에 코드에 있던 위치"로 다뤄진다
	 * Effects:  previousComments에 positions를 더한다. 캔버스는 바꾸지 않는다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	void rememberPinned(Map<String, Point> positions) {
		Map<String, Point> merged = new LinkedHashMap<String, Point>(previousComments);
		merged.putAll(positions);
		previousComments = merged;
	}

	/**
	 * Purpose:  저장할 때 적을 상자 위치. 격자에 맞지 않는 @layout 좌표(예: 123 87)는 UMLet이 격자에 맞춰 (120, 80)에 그리므로,
	 *           그 상자를 옮기지 않았으면 사람이 쓴 좌표를 그대로 둔다(#109 B6).
	 * Requires: EDT
	 * Ensures:  result의 이름 == boxPositions()의 이름. 이름 n마다 코드에 있던 위치 c(previousComments[n])가 있고
	 *           onGrid(c) == boxPositions()[n]이면 result[n] == c, 아니면 result[n] == boxPositions()[n]
	 *           (확대 100%, 원점 보정한 절대 px)
	 * Effects:  캔버스 요소를 읽기만 한다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	Map<String, Point> positionsToPin() {
		Map<String, Point> result = new LinkedHashMap<String, Point>();
		for (Map.Entry<String, Point> entry : shownBoxPositions().entrySet()) {
			Point code = previousComments.get(entry.getKey());
			boolean kept = code != null && entry.getValue().equals(onGrid(code));
			result.put(entry.getKey(), kept ? code : entry.getValue());
		}
		return result;
	}

	/**
	 * Purpose:  UMLet은 캔버스를 갱신할 때마다 요소 위치를 격자(확대 100%에서 10 px)에 맞춰 내림한다(DrawPanel.updatePanelAndScrollbars).
	 *           @layout 좌표를 미리 같은 칸으로 내려 변환하면 연결선 끝점이 그려진 상자 테두리에 붙는다(#109 B6).
	 * Requires: positions의 값은 확대 100% 기준 절대 px
	 * Ensures:  result의 이름 == positions의 이름 && result[n] == (⌊x/10⌋·10, ⌊y/10⌋·10) (음수도 내림)
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	static Map<String, Point> onGrid(Map<String, Point> positions) {
		Map<String, Point> result = new LinkedHashMap<String, Point>();
		for (Map.Entry<String, Point> entry : positions.entrySet()) {
			result.put(entry.getKey(), onGrid(entry.getValue()));
		}
		return result;
	}

	private static Point onGrid(Point p) {
		int grid = Constants.DEFAULTGRIDSIZE;
		return new Point(Math.floorDiv(p.getX(), grid) * grid, Math.floorDiv(p.getY(), grid) * grid);
	}

	/**
	 * Requires: EDT
	 * Ensures:  result == 화면에 있는 클래스·참여자 상자 이름 → 위치(확대 100%, 원점 보정한 절대 좌표, CanvasMoves.toLayoutPoint와 같음)
	 * Effects:  캔버스 요소를 읽기만 한다.
	 */
	Map<String, Point> boxPositions() {
		return shownBoxPositions();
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
	 * Requires: EDT && comments는 새 시퀀스 모델에서 읽은 @layout 위치
	 * Ensures: result.keySet() == comments.keySet(). 좌표는 확대 100% 기준 절대 px.
	 *          새로 적거나 바꾼 주석은 그 값을 쓰고, 그대로인 주석의 참여자가 화면에 있으면 현재 위치를 쓴다.
	 * Effects: 화면 위치와 직전 주석을 읽는다. 주석이 없는 참여자는 고정하지 않는다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	Map<String, Point> sequenceFixedPositions(Map<String, Point> comments) {
		Map<String, Point> fixed = onGrid(comments);
		Map<String, Point> shown = previousSequence == null ? Collections.<String, Point> emptyMap() : shownBoxPositions();
		for (Map.Entry<String, Point> comment : comments.entrySet()) {
			Point current = shown.get(comment.getKey());
			if (current != null && samePosition(comment.getValue(), previousComments.get(comment.getKey()))) {
				fixed.put(comment.getKey(), current);
			}
		}
		return fixed;
	}

	/**
	 * Requires: EDT
	 * Ensures: previousSequence == null이면 result == null. 그 밖에는 직전 배치의 참여자 머리 상자 위치만
	 *          현재 화면 위치(확대 100%, 원점 보정한 절대 px)로 갱신한 배치. 화면에 없는 상자는 직전 위치 유지.
	 * Effects: 생성 요소의 현재 위치를 읽는다. 직전 배치와 캔버스는 바꾸지 않는다.
	 */
	SequenceLayout sequencePreviousLayout() {
		if (previousSequence == null) {
			return null;
		}
		Map<String, Point> shown = shownBoxPositions();
		List<ElementSpec> specs = new ArrayList<ElementSpec>();
		for (ElementSpec spec : previousSequence.specs) {
			Point current = spec.getKey().startsWith("participant:") ? shown.get(CanvasMoves.layoutName(spec.getKey())) : null;
			if (current != null) {
				Rectangle bounds = spec.getBounds();
				spec = new ElementSpec(spec.getKey(), spec.getId(),
						new Rectangle(current.getX(), current.getY(), bounds.getWidth(), bounds.getHeight()),
						spec.getPanelAttributes(), spec.getAdditionalAttributes());
			}
			specs.add(spec);
		}
		return new SequenceLayout(specs, previousSequence.skipped);
	}

	/**
	 * Requires: EDT; prefix is "class:"
	 * Ensures: result maps currently displayed box names to absolute positions at 100% zoom,
	 *          compensating for the panel's scrolling origin; missing/deleted elements are omitted.
	 * Effects: reads the live positions of the elements generated by this applier.
	 */
	private Map<String, Point> fixedPositions(String prefix, Map<String, Point> comments) {
		Map<String, Point> fixed = onGrid(comments);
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
