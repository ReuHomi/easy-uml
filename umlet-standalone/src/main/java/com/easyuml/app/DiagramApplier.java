package com.easyuml.app;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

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
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.parser.model.StyleRule;
import com.easyuml.sequence.SequenceDiagramConverter;
import com.easyuml.sequence.SequenceLayout;
import com.easyuml.sync.BoxComments;
import com.easyuml.sync.BoxLook;
import com.easyuml.sync.CanvasMoves;
import com.easyuml.sync.CanvasStyles;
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
	private final StyleSink onBoxesRestyled;
	/** 생성 요소 위에서 마우스 단추를 누르고 있음. 끄는 중의 크기 변경 명령은 놓을 때 한 번에 적는다. */
	private boolean pressed;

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
	DiagramApplier(DiagramHandler handler, Consumer<Map<String, Point>> onBoxesMoved) {
		this(handler, onBoxesMoved, null);
	}

	/**
	 * Requires: handler != null. onBoxesMoved, onBoxesRestyled may be null (changes are then only tracked).
	 * Effects: handler의 명령 실행·되돌리기 뒤 reportStyles를 부르도록 등록한다(마우스를 누르고 있지 않을 때, EDT 다음 차례).
	 */
	DiagramApplier(DiagramHandler handler, Consumer<Map<String, Point>> onBoxesMoved, StyleSink onBoxesRestyled) {
		this.handler = handler;
		this.onBoxesMoved = onBoxesMoved;
		this.onBoxesRestyled = onBoxesRestyled;
		handler.getController().addCommandListener(() -> {
			if (!pressed) {
				// 색·글자 크기 메뉴, 되돌리기 등. 명령이 끝난 뒤 화면 값을 읽는다
				SwingUtilities.invokeLater(this::reportStyles);
			}
		});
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
			// UMLet's own listener finishes the drag (MoveEnd) in the same event; read positions after it.
			// 크기·색을 먼저 적는다: style 줄 위치는 마지막으로 해석한 글 기준이라 @layout 줄을 더하기 전이어야 한다.
			SwingUtilities.invokeLater(() -> {
				reportStyles();
				reportMoves();
			});
		}
	}

	/**
	 * Requires: EDT && result != null && result.isOk() && result.kind is class or sequence
	 * Ensures: the diagram contains exactly the converted Mermaid elements plus its unrelated elements;
	 *          subsequent updates preserve the displayed positions of existing class/participant boxes;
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
		if ("class".equals(result.getKind())) {
			ClassModel model = result.getClassModel();
			comments = LayoutComments.readComments(model.getComments());
			Map<String, int[]> sizes = BoxComments.readSizes(model.getComments());
			Map<String, Integer> fonts = BoxComments.readFonts(model.getComments());
			nextClass = ClassDiagramConverter.convert(model, fixedPositions("class:", comments), sizes, fonts, previousClass, measurer);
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
			nextSequence = SequenceDiagramConverter.convert(model, fixedPositions("participant:", comments),
					BoxComments.readSizes(model.getComments()), BoxComments.readFonts(model.getComments()), previousSequence, measurer);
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
		drawnLooks.clear();
		drawnPositions.clear();
		for (Map.Entry<String, GridElement> entry : generated.entrySet()) {
			drawnLooks.put(entry.getValue(), look(entry.getKey(), entry.getValue()));
			drawnPositions.put(entry.getValue(), position(entry.getValue()));
		}
		shownPositions = shownBoxPositions();
		codeLooks = shownBoxLooks();
		reopenSizes = nextReopenSizes;
		drawnStyles = styles;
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
		drawnLooks.clear();
		drawnPositions.clear();
		shownPositions = new LinkedHashMap<String, Point>();
		codeLooks = new LinkedHashMap<String, BoxLook>();
		reopenSizes = new LinkedHashMap<String, int[]>();
		drawnStyles = Collections.emptyList();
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
		if (!codeLooks.equals(shownBoxLooks())) {
			return true;
		}
		for (GridElement element : drawnLooks.keySet()) {
			if (!now.contains(element)) {
				return true;
			}
		}
		Point shift = null; // 모든 요소에 공통인 이동량. 하나라도 다르면 배치가 바뀐 것이다
		Map<String, Point> boxes = shownBoxPositions();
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
	 */
	private String look(String key, GridElement element) {
		String kind = boxKind(key);
		if (kind == null) {
			Rectangle bounds = element.getRectangle();
			int gridSize = handler.getGridSize();
			return element.getPanelAttributes() + "\u0000" + element.getAdditionalAttributes() + "\u0000"
					+ bounds.getWidth() * Constants.DEFAULTGRIDSIZE / gridSize + "x" + bounds.getHeight() * Constants.DEFAULTGRIDSIZE / gridSize;
		}
		StringBuilder panel = new StringBuilder();
		for (String line : element.getPanelAttributes().split("\n", -1)) {
			boolean styled = line.startsWith("fontsize=") || "class:".equals(kind) && (line.startsWith("bg=") || line.startsWith("fg="));
			if (!styled) {
				panel.append(line).append('\n');
			}
		}
		return panel + "\u0000" + element.getAdditionalAttributes();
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
	 *           (참여자 색은 코드에 적을 형식이 없다)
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
		CanvasStyles.Edits edits = CanvasStyles.changes(codeLooks, now);
		if (edits.isEmpty()) {
			return;
		}
		Map<String, Set<BoxLook.Aspect>> missed = onBoxesRestyled.write(edits, drawnStyles);
		codeLooks = CanvasStyles.synced(codeLooks, now, missed);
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
		CanvasStyles.Edits edits = CanvasStyles.changes(codeLooks, now);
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

	/** Ensures: 마지막으로 그린 코드의 색 문장(없으면 빈 목록) */
	List<StyleRule> drawnStyles() {
		return drawnStyles;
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
	 * Purpose:  저장할 때 화면 위치를 코드의 @layout 줄로 적고도 다시 그리지 않으므로, 적은 위치를 여기서 기억한다.
	 *           기억하지 않으면 다음 apply가 이 줄을 "사람이 코드에서 고친 위치"로 보고, 그 사이 방향키로 옮긴 상자를 되돌린다.
	 * Requires: EDT && positions는 boxPositions()의 결과(확대 100%, 원점 보정한 절대 좌표)이고 그대로 코드에 적었음
	 * Ensures:  이후 apply에서 positions의 이름은 "직전에 코드에 있던 위치"로 다뤄진다(fixedPositions 규칙)
	 * Effects:  previousComments에 positions를 더한다. 캔버스는 바꾸지 않는다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	void rememberPinned(Map<String, Point> positions) {
		Map<String, Point> merged = new LinkedHashMap<String, Point>(previousComments);
		merged.putAll(positions);
		previousComments = merged;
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
