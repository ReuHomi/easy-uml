package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
	 *           (fixed가 일부 이름에만 있으면 고정 상자와 자동 배치 상자가 겹칠 수 있다. 겹침 처리는 sync 연결 때 정한다)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static ClassLayout convert(ClassModel model, Map<String, Point> fixed, ClassLayout previous, TextMeasurer measurer) {
		Map<String, Point> fixedPositions = fixed == null ? Collections.<String, Point> emptyMap() : fixed;
		Map<String, List<String>> colors = ClassColors.resolve(model.getStyles());

		List<String> names = new ArrayList<String>();
		Map<String, String> panels = new HashMap<String, String>();
		Map<String, int[]> sizes = new HashMap<String, int[]>();
		for (ClassNode node : model.getClasses()) {
			List<String> c = colors.get(node.getName());
			String panel = ClassTextBuilder.panelText(node, c == null ? Collections.<String> emptyList() : c);
			names.add(node.getName());
			panels.put(node.getName(), panel);
			sizes.put(node.getName(), BoxSizer.size(panel, measurer));
		}

		Map<String, Integer> lollipopCount = new HashMap<String, Integer>();
		Map<String, Integer> lollipopExtra = new HashMap<String, Integer>();
		for (Relation r : model.getRelations()) {
			String box = lollipopBox(r);
			if (box != null && sizes.containsKey(box)) {
				String iface = LOLLIPOP.equals(r.getFromEnd()) ? r.getFrom() : r.getTo();
				int n = increment(lollipopCount, box);
				int[] size = sizes.get(box);
				size[1] = Math.max(size[1], RelationRouter.LOLLIPOP_FIRST + (n - 1) * RelationRouter.LOLLIPOP_STEP + 20);
				int extra = BoxSizer.ceil10(RelationRouter.LOLLIPOP_DISTANCE + 10 + measurer.width(iface));
				lollipopExtra.put(box, Math.max(extra, lollipopExtra.containsKey(box) ? lollipopExtra.get(box) : 0));
			}
		}

		Map<String, Rectangle> boxes = placeBoxes(model, names, sizes, lollipopExtra, fixedPositions, previous);

		List<ElementSpec> elements = new ArrayList<ElementSpec>();
		for (String name : names) {
			elements.add(new ElementSpec("class:" + name, ElementId.UMLClass, boxes.get(name), panels.get(name), ""));
		}
		elements.addAll(relations(model.getRelations(), boxes));
		return new ClassLayout(elements);
	}

	private static Map<String, Rectangle> placeBoxes(ClassModel model, List<String> names, Map<String, int[]> sizes, Map<String, Integer> lollipopExtra,
			Map<String, Point> fixed, ClassLayout previous) {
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
				int width = before == null ? size[0] : Math.max(size[0], before.getBounds().getWidth());
				box = new Rectangle(p.getX(), p.getY(), width, size[1]);
			}
			else if (before != null) {
				Rectangle b = before.getBounds();
				box = new Rectangle(b.getX(), b.getY(), Math.max(size[0], b.getWidth()), size[1]);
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

		int x = BoxSizer.ceil10(Math.max(ClassLayouter.ORIGIN, right + NEW_CLASS_GAP));
		int y = ClassLayouter.ORIGIN;
		for (String name : newNames) {
			int[] size = sizes.get(name);
			boxes.put(name, new Rectangle(x, y, size[0], size[1]));
			y += size[1] + NEW_CLASS_GAP;
		}

		Map<String, Rectangle> ordered = new LinkedHashMap<String, Rectangle>();
		for (String name : names) {
			ordered.put(name, boxes.get(name));
		}
		return ordered;
	}

	private static List<ElementSpec> relations(List<Relation> relations, Map<String, Rectangle> boxes) {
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
