package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.Relation;

/**
 * 클래스 모델 → UMLet 요소 목록. 캔버스는 건드리지 않는다(적용은 DiagramApplier 한 곳).
 * 설계: docs/class/design.md 2절, 9절, 11절
 */
public final class ClassDiagramConverter {

	private static final String LOLLIPOP = "lollipop";
	private static final int NEW_CLASS_GAP = 60;
	private static final int MIN_CLEARANCE = 20;

	private ClassDiagramConverter() {}

	/**
	 * Purpose:  모델을 그릴 UMLet 요소로 바꾼다. 고정 위치와 이전 배치가 있으면 그 자리를 지킨다.
	 * Requires: model != null && measurer != null
	 *           && fixed: 이름 → 상자 왼쪽 위(확대 100% 기준 절대 px). 없으면 null 또는 빈 맵
	 *           && previous: 같은 화면의 이전 결과. 처음이면 null
	 * Ensures:  result의 앞부분 == model.classes마다(모델 순서) key "class:<name>", id UMLClass,
	 *             panelAttributes == ClassTextBuilder.panelText(그 클래스, ClassColors 결과)인 요소 하나
	 *           && 뒷부분 == model.relations 중 그릴 수 있는 것마다(index 순서) key "relation:<index>", id Relation,
	 *             panelAttributes == RelationTextBuilder.panelText(관계)인 요소 하나.
	 *             그릴 수 없는 것 == 양 끝이 모두 lollipop이거나, lollipop이 아닌 끝 이름의 클래스가 없는 관계
	 *           && 모든 bounds는 확대 100% 기준 절대 px. 상자 너비·높이와 연결선 bounds는 10의 배수
	 *           && 상자 쪽 연결선 끝점은 그 상자 테두리에서 1px 안(절대 좌표 = 연결선 bounds 위치 + 점)
	 *              첫 점은 from 쪽, 마지막 점은 to 쪽
	 *           && fixed에 있는 이름: 상자 (x, y) == fixed 값,
	 *              너비 == previous에 같은 key가 있으면 max(이전 너비, 필요 너비), 없으면 필요 너비
	 *           && 그 밖에 previous에 같은 key가 있는 이름: (x, y) == 이전 (x, y), 너비 == max(이전 너비, 필요 너비)
	 *           && previous가 null이면 상자 위치는 ClassLayouter.layout 결과
	 *           && previous가 있고 fixed·previous 어디에도 없는 새 이름: 관계로 이어진 상자가 있으면 besideRelated 자리,
	 *              없으면 남은 상자들 오른쪽 60px 열에서 위부터 firstFree 자리. 새 상자는 다른 상자와 겹치지 않는다
	 *           (fixed가 일부 이름에만 있으면 고정 상자와 자동 배치 상자가 겹칠 수 있다. 겹침 처리는 sync 연결 때 정한다)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static ClassLayout convert(ClassModel model, Map<String, Point> fixed, ClassLayout previous, TextMeasurer measurer) {
		return convert(model, fixed, null, null, previous, measurer);
	}

	/**
	 * Purpose:  convert에 손으로 정한 상자 크기(`%% @size`)와 글자 크기(`%% @font`)를 더한다.
	 * Requires: convert(model, fixed, previous, measurer)의 Requires
	 *           && sizes: 이름 → {너비, 높이}(확대 100% 기준 px, 1 이상). 없으면 null 또는 빈 맵
	 *           && fonts: 이름 → UMLet 글자 크기(1 이상). 없으면 null 또는 빈 맵
	 * Ensures:  sizes와 fonts가 비면 result == convert(model, fixed, previous, measurer)
	 *           && fonts[n]이 있으면 상자 n의 패널 글 == ClassTextBuilder.panelText(그 클래스, 색 줄 ++ ["fontsize=" + fonts[n]])
	 *              이고 필요 크기는 ScaledTextMeasurer.of(measurer, fonts[n])로 잰 BoxSizer.size
	 *           && sizes[n]이 있으면 상자 n의 너비 == max(BoxSizer.manualSide(sizes[n][0]), 필요 너비), 높이 == max(BoxSizer.manualSide(sizes[n][1]), 필요 높이)
	 *              (manualSide: 올림10 후 BoxSizer.MAX_SIDE로 제한).
	 *              previous의 너비는 쓰지 않는다(손으로 줄인 크기를 지키기 위함)
	 *           && 그 밖은 convert(model, fixed, previous, measurer)의 Ensures와 같다
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static ClassLayout convert(ClassModel model, Map<String, Point> fixed, Map<String, int[]> sizes, Map<String, Integer> fonts,
			ClassLayout previous, TextMeasurer measurer) {
		return convert(model, fixed, sizes, fonts, null, previous, measurer);
	}

	/**
	 * Purpose:  convert에 손으로 바꾼 연결선 경로(`%% @route`)를 더한다.
	 * Requires: convert(model, fixed, sizes, fonts, previous, measurer)의 Requires
	 *           && routes: 관계 index(relations[].index) → 경로. 없으면 null 또는 빈 맵
	 * Ensures:  routes가 비면 result == convert(model, fixed, sizes, fonts, previous, measurer)
	 *           && routes[r.index]가 있고 r의 어느 끝도 lollipop이 아니며 양 끝 상자가 있으면,
	 *              "relation:<index>" 요소의 점 == routes[r.index].points(from 상자, to 상자) (절대 px, toRelationGeometry로 바꿈)
	 *           && 경로가 있는 관계도 같은 두 상자 사이 다른 선의 벌림 계산에는 그대로 센다
	 * Effects:  없음
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static ClassLayout convert(ClassModel model, Map<String, Point> fixed, Map<String, int[]> sizes, Map<String, Integer> fonts,
			Map<Integer, RelationRoute> routes, ClassLayout previous, TextMeasurer measurer) {
		Map<Integer, RelationRoute> manualRoutes = routes == null ? Collections.<Integer, RelationRoute> emptyMap() : routes;
		Map<String, Point> fixedPositions = fixed == null ? Collections.<String, Point> emptyMap() : fixed;
		Map<String, int[]> manualSizes = sizes == null ? Collections.<String, int[]> emptyMap() : sizes;
		Map<String, Integer> manualFonts = fonts == null ? Collections.<String, Integer> emptyMap() : fonts;
		Map<String, List<String>> colors = ClassColors.resolve(model.getStyles());

		List<String> names = new ArrayList<String>();
		Map<String, String> panels = new HashMap<String, String>();
		Map<String, int[]> boxSizes = new HashMap<String, int[]>();
		for (ClassNode node : model.getClasses()) {
			String name = node.getName();
			List<String> settings = new ArrayList<String>();
			if (colors.containsKey(name)) {
				settings.addAll(colors.get(name));
			}
			Integer font = manualFonts.get(name);
			if (font != null) {
				settings.add("fontsize=" + font);
			}
			String panel = ClassTextBuilder.panelText(node, settings);
			int[] size = BoxSizer.size(panel, ScaledTextMeasurer.of(measurer, font));
			int[] manual = manualSizes.get(name);
			if (manual != null) {
				size = new int[] { Math.max(BoxSizer.manualSide(manual[0]), size[0]), Math.max(BoxSizer.manualSide(manual[1]), size[1]) };
			}
			names.add(name);
			panels.put(name, panel);
			boxSizes.put(name, size);
		}

		Map<String, Integer> lollipopCount = new HashMap<String, Integer>();
		Map<String, Integer> lollipopExtra = new HashMap<String, Integer>();
		for (Relation r : model.getRelations()) {
			String box = lollipopBox(r);
			if (box != null && boxSizes.containsKey(box)) {
				String iface = LOLLIPOP.equals(r.getFromEnd()) ? r.getFrom() : r.getTo();
				int n = increment(lollipopCount, box);
				int[] size = boxSizes.get(box);
				size[1] = Math.max(size[1], RelationRouter.LOLLIPOP_FIRST + (n - 1) * RelationRouter.LOLLIPOP_STEP + 20);
				int extra = BoxSizer.ceil10(RelationRouter.LOLLIPOP_DISTANCE + 10 + measurer.width(iface));
				lollipopExtra.put(box, Math.max(extra, lollipopExtra.containsKey(box) ? lollipopExtra.get(box) : 0));
			}
		}

		Map<String, Rectangle> boxes = placeBoxes(model, names, boxSizes, lollipopExtra, fixedPositions, manualSizes.keySet(), previous);

		List<ElementSpec> elements = new ArrayList<ElementSpec>();
		for (String name : names) {
			elements.add(new ElementSpec("class:" + name, ElementId.UMLClass, boxes.get(name), panels.get(name), ""));
		}
		elements.addAll(relations(model.getRelations(), boxes, manualRoutes));
		return new ClassLayout(elements);
	}

	private static Map<String, Rectangle> placeBoxes(ClassModel model, List<String> names, Map<String, int[]> sizes, Map<String, Integer> lollipopExtra,
			Map<String, Point> fixed, Set<String> manualSized, ClassLayout previous) {
		Map<String, int[]> slots = new HashMap<String, int[]>();
		for (String name : names) {
			int extra = lollipopExtra.containsKey(name) ? lollipopExtra.get(name) : 0;
			slots.put(name, new int[] { sizes.get(name)[0] + extra, sizes.get(name)[1] });
		}
		Map<String, Point> laidOut = ClassLayouter.layout(names, slots, model.getRelations(), model.getDirection());

		Map<String, Rectangle> boxes = new LinkedHashMap<String, Rectangle>();
		List<String> newNames = new ArrayList<String>();
		int right = 0;
		for (String name : names) {
			int[] size = sizes.get(name);
			ElementSpec before = previous == null ? null : previous.find("class:" + name);
			Rectangle box;
			if (fixed.containsKey(name)) {
				Point p = fixed.get(name);
				int width = before == null || manualSized.contains(name) ? size[0] : Math.max(size[0], before.getBounds().getWidth());
				box = new Rectangle(p.getX(), p.getY(), width, size[1]);
			}
			else if (before != null) {
				Rectangle b = before.getBounds();
				int width = manualSized.contains(name) ? size[0] : Math.max(size[0], b.getWidth());
				box = new Rectangle(b.getX(), b.getY(), width, size[1]);
			}
			else if (previous == null) {
				Point p = laidOut.get(name);
				box = new Rectangle(p.getX(), p.getY(), size[0], size[1]);
			}
			else {
				newNames.add(name);
				continue;
			}
			boxes.put(name, box);
			int extra = lollipopExtra.containsKey(name) ? lollipopExtra.get(name) : 0;
			right = Math.max(right, box.getX() + box.getWidth() + extra);
		}

		int columnX = BoxSizer.ceil10(Math.max(ClassLayouter.ORIGIN, right + NEW_CLASS_GAP));
		List<String> waiting = new ArrayList<String>(newNames);
		while (!waiting.isEmpty()) {
			String name = null;
			Rectangle anchor = null;
			for (String candidate : waiting) {
				anchor = relatedBox(candidate, model.getRelations(), boxes);
				if (anchor != null) {
					name = candidate;
					break;
				}
			}
			if (name == null) {
				name = waiting.get(0);
			}
			waiting.remove(name);
			int[] size = sizes.get(name);
			int extra = lollipopExtra.containsKey(name) ? lollipopExtra.get(name) : 0;
			List<Rectangle> occupied = occupied(boxes, lollipopExtra);
			Rectangle slot = anchor == null
					? firstFree(columnX, ClassLayouter.ORIGIN, size[0] + extra, size[1], false, occupied)
					: besideRelated(anchor, size[0] + extra, size[1], model.getDirection(), occupied);
			boxes.put(name, new Rectangle(slot.getX(), slot.getY(), size[0], size[1]));
		}

		Map<String, Rectangle> ordered = new LinkedHashMap<String, Rectangle>();
		for (String name : names) {
			ordered.put(name, boxes.get(name));
		}
		return ordered;
	}

	/**
	 * Purpose:  새 클래스를 붙일 기존 상자. 관계 근처에 두기 위함(설계 9절).
	 * Requires: relations는 모델 순서, placed는 이미 자리가 정해진 상자(확대 100% 기준 절대 px)
	 * Ensures:  result == 모델 순서로 첫 관계 r 중 name이 한쪽 끝이고, 다른 끝 o ≠ name, o ∈ placed,
	 *             r의 어느 끝도 lollipop이 아닌 r의 placed[o]. 없으면 null
	 * Effects:  없음
	 */
	static Rectangle relatedBox(String name, List<Relation> relations, Map<String, Rectangle> placed) {
		for (Relation r : relations) {
			if (LOLLIPOP.equals(r.getFromEnd()) || LOLLIPOP.equals(r.getToEnd())) {
				continue;
			}
			String other = name.equals(r.getFrom()) ? r.getTo() : name.equals(r.getTo()) ? r.getFrom() : null;
			if (other != null && !other.equals(name) && placed.containsKey(other)) {
				return placed.get(other);
			}
		}
		return null;
	}

	/**
	 * Purpose:  관계로 이어진 상자의 direction 다음 쪽 첫 빈 칸(설계 9절).
	 * Requires: anchor != null && width > 0 && height > 0 && occupied의 사각형과 anchor는 확대 100% 기준 절대 px
	 * Ensures:  시작점 == TB(기본)·TD: (anchor.x, anchor 아래 + 80), BT: (anchor.x, anchor 위 − 80 − height),
	 *             LR: (anchor 오른쪽 + 80, anchor.y), RL: (anchor.x − 80 − width, anchor.y)
	 *           && result == firstFree(시작점, width, height, TB·BT는 오른쪽으로 / LR·RL은 아래로 밀기, occupied)
	 * Effects:  없음
	 */
	static Rectangle besideRelated(Rectangle anchor, int width, int height, String direction, List<Rectangle> occupied) {
		int gap = ClassLayouter.GAP_BETWEEN_LAYERS;
		if ("LR".equals(direction)) {
			return firstFree(anchor.getX() + anchor.getWidth() + gap, anchor.getY(), width, height, false, occupied);
		}
		if ("RL".equals(direction)) {
			return firstFree(anchor.getX() - gap - width, anchor.getY(), width, height, false, occupied);
		}
		if ("BT".equals(direction)) {
			return firstFree(anchor.getX(), anchor.getY() - gap - height, width, height, true, occupied);
		}
		return firstFree(anchor.getX(), anchor.getY() + anchor.getHeight() + gap, width, height, true, occupied);
	}

	/**
	 * Purpose:  (x, y)에서 시작해 한 방향으로만 밀어 다른 상자와 겹치지 않는 첫 자리를 찾는다.
	 * Requires: width > 0 && height > 0 && 좌표는 확대 100% 기준 절대 px
	 * Ensures:  result.width == width && result.height == height
	 *           && slideRight이면 result.y == y && result.x >= x, 아니면 result.x == x && result.y >= y
	 *           && ∀ o ∈ occupied: result와 o 사이 가로 또는 세로 간격 >= 20 (겹치지 않음)
	 *           && 그런 자리 중 미는 방향 좌표가 가장 작은 것은 아닐 수 있다(장애물 오른쪽·아래 끝 + 60으로 건너뜀)
	 * Effects:  없음
	 */
	static Rectangle firstFree(int x, int y, int width, int height, boolean slideRight, List<Rectangle> occupied) {
		Rectangle slot = new Rectangle(x, y, width, height);
		for (int guard = 0; guard <= occupied.size(); guard++) {
			Rectangle hit = null;
			for (Rectangle o : occupied) {
				if (tooClose(slot, o)) {
					hit = o;
					break;
				}
			}
			if (hit == null) {
				return slot;
			}
			slot = slideRight
					? new Rectangle(hit.getX() + hit.getWidth() + NEW_CLASS_GAP, y, width, height)
					: new Rectangle(x, hit.getY() + hit.getHeight() + NEW_CLASS_GAP, width, height);
		}
		return slot;
	}

	private static boolean tooClose(Rectangle a, Rectangle b) {
		return a.getX() < b.getX() + b.getWidth() + MIN_CLEARANCE && b.getX() < a.getX() + a.getWidth() + MIN_CLEARANCE
				&& a.getY() < b.getY() + b.getHeight() + MIN_CLEARANCE && b.getY() < a.getY() + a.getHeight() + MIN_CLEARANCE;
	}

	private static List<Rectangle> occupied(Map<String, Rectangle> boxes, Map<String, Integer> lollipopExtra) {
		List<Rectangle> result = new ArrayList<Rectangle>();
		for (Map.Entry<String, Rectangle> e : boxes.entrySet()) {
			Rectangle b = e.getValue();
			int extra = lollipopExtra.containsKey(e.getKey()) ? lollipopExtra.get(e.getKey()) : 0;
			result.add(new Rectangle(b.getX(), b.getY(), b.getWidth() + extra, b.getHeight()));
		}
		return result;
	}

	private static List<ElementSpec> relations(List<Relation> relations, Map<String, Rectangle> boxes, Map<Integer, RelationRoute> routes) {
		Map<String, Integer> pairTotal = new HashMap<String, Integer>();
		for (Relation r : relations) {
			if (isStraight(r, boxes)) {
				increment(pairTotal, pairKey(r.getFrom(), r.getTo()));
			}
		}
		Map<String, Integer> pairSeen = new HashMap<String, Integer>();
		Map<String, Integer> selfSeen = new HashMap<String, Integer>();
		Map<String, Integer> lollipopSeen = new HashMap<String, Integer>();

		List<ElementSpec> result = new ArrayList<ElementSpec>();
		for (Relation r : relations) {
			List<Point> points;
			String box = lollipopBox(r);
			if (box != null) {
				if (!boxes.containsKey(box)) {
					continue;
				}
				int k = increment(lollipopSeen, box) - 1;
				points = RelationRouter.lollipop(boxes.get(box), k, LOLLIPOP.equals(r.getFromEnd()));
			}
			else if (LOLLIPOP.equals(r.getFromEnd()) || !boxes.containsKey(r.getFrom()) || !boxes.containsKey(r.getTo())) {
				continue;
			}
			else if (r.getFrom().equals(r.getTo())) {
				int k = increment(selfSeen, r.getFrom()) - 1;
				points = RelationRouter.selfLoop(boxes.get(r.getFrom()), k);
			}
			else {
				String key = pairKey(r.getFrom(), r.getTo());
				int k = increment(pairSeen, key) - 1;
				boolean reversed = r.getFrom().compareTo(r.getTo()) > 0;
				points = RelationRouter.straight(boxes.get(r.getFrom()), boxes.get(r.getTo()), k, pairTotal.get(key), reversed);
			}
			RelationRoute route = routes.get(r.getIndex());
			if (route != null && box == null) {
				points = route.points(boxes.get(r.getFrom()), boxes.get(r.getTo()));
			}
			RelationRouter.Geometry g = RelationRouter.toRelationGeometry(points);
			result.add(new ElementSpec("relation:" + r.getIndex(), ElementId.Relation, g.bounds, RelationTextBuilder.panelText(r), g.attributes));
		}
		return result;
	}

	/** 한쪽 끝만 lollipop이면 상자가 있는 쪽 이름, 아니면 null. */
	private static String lollipopBox(Relation r) {
		boolean fromLollipop = LOLLIPOP.equals(r.getFromEnd());
		boolean toLollipop = LOLLIPOP.equals(r.getToEnd());
		if (fromLollipop == toLollipop) {
			return null;
		}
		return fromLollipop ? r.getTo() : r.getFrom();
	}

	private static boolean isStraight(Relation r, Map<String, Rectangle> boxes) {
		return !LOLLIPOP.equals(r.getFromEnd()) && !LOLLIPOP.equals(r.getToEnd()) && !r.getFrom().equals(r.getTo())
				&& boxes.containsKey(r.getFrom()) && boxes.containsKey(r.getTo());
	}

	private static String pairKey(String a, String b) {
		return a.compareTo(b) <= 0 ? a + "\u0000" + b : b + "\u0000" + a;
	}

	private static int increment(Map<String, Integer> counts, String key) {
		Integer c = counts.get(key);
		int next = c == null ? 1 : c + 1;
		counts.put(key, next);
		return next;
	}
}
