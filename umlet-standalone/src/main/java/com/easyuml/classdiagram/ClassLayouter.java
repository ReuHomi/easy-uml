package com.easyuml.classdiagram;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baselet.control.basics.geom.Point;
import com.easyuml.parser.model.Relation;

/**
 * 처음 배치: 관계 방향 기준 계층형 배치(Sugiyama 방식을 줄인 것). 무작위 없음.
 * 설계: docs/class/design.md 8절
 */
public final class ClassLayouter {

	static final int ORIGIN = 20;
	static final int GAP_IN_LAYER = 60;
	static final int GAP_BETWEEN_LAYERS = 80;
	static final int SWEEPS = 4;

	private static final List<String> PARENT_ENDS = Arrays.asList("extension", "composition", "aggregation");

	private ClassLayouter() {}

	/**
	 * Purpose:  같은 입력은 늘 같은 배치를 낸다. 결과는 입력 순서에만 달려 있다.
	 * Requires: names: 서로 다른 클래스 이름(모델 순서)
	 *           && sizes.keySet() ⊇ names && 각 값 {너비, 높이}가 10의 배수 && > 0
	 *           && direction ∈ {null, TB, BT, LR, RL}
	 * Ensures:  result.keySet() == names
	 *           && 각 점은 상자 왼쪽 위, 캔버스 원점 기준 절대 좌표, 확대 100% 기준 px, 10의 배수, >= 20
	 *           && 서로 다른 두 이름의 상자(sizes 크기)는 겹치지 않음
	 *           && TB(또는 null)에서 위→아래 간선(above)은 아래 상자의 y > 위 상자의 y
	 *              (순환을 끊으며 뒤집은 간선은 반대), BT는 위아래, LR·RL은 가로로 같은 관계
	 * Effects:  없음
	 */
	public static Map<String, Point> layout(List<String> names, Map<String, int[]> sizes, List<Relation> relations, String direction) {
		Map<String, Integer> order = new HashMap<String, Integer>();
		for (int i = 0; i < names.size(); i++) {
			order.put(names.get(i), i);
		}
		Map<String, List<String>> down = new LinkedHashMap<String, List<String>>();
		Map<String, List<String>> up = new LinkedHashMap<String, List<String>>();
		for (String name : names) {
			down.put(name, new ArrayList<String>());
			up.put(name, new ArrayList<String>());
		}
		for (String[] edge : acyclic(names, edges(names, relations))) {
			down.get(edge[0]).add(edge[1]);
			up.get(edge[1]).add(edge[0]);
		}

		List<List<String>> layers = layers(names, down, up);
		order(layers, down, up, order);
		return coordinates(layers, sizes, direction);
	}

	/**
	 * Ensures: 관계마다(양 끝이 names에 있고, 자기 자신이 아니고, lollipop이 아닌 것) 간선 {위, 아래} 하나, index 순.
	 *          위 = 끝 표시가 extension·composition·aggregation인 쪽(from 먼저 봄),
	 *          없으면 dependency 화살표를 보내는 쪽, 그것도 없으면 from
	 */
	static List<String[]> edges(List<String> names, List<Relation> relations) {
		Set<String> known = new HashSet<String>(names);
		List<String[]> edges = new ArrayList<String[]>();
		for (Relation r : relations) {
			if (!known.contains(r.getFrom()) || !known.contains(r.getTo()) || r.getFrom().equals(r.getTo())
					|| "lollipop".equals(r.getFromEnd()) || "lollipop".equals(r.getToEnd())) {
				continue;
			}
			boolean fromAbove;
			if (PARENT_ENDS.contains(r.getFromEnd())) {
				fromAbove = true;
			}
			else if (PARENT_ENDS.contains(r.getToEnd())) {
				fromAbove = false;
			}
			else {
				fromAbove = !"dependency".equals(r.getFromEnd()) || "dependency".equals(r.getToEnd());
			}
			edges.add(fromAbove ? new String[] { r.getFrom(), r.getTo() } : new String[] { r.getTo(), r.getFrom() });
		}
		return edges;
	}

	/** 모델 순서 깊이 우선 탐색으로 되돌아가는 간선만 뒤집는다. */
	static List<String[]> acyclic(List<String> names, List<String[]> edges) {
		Map<String, List<Integer>> out = new HashMap<String, List<Integer>>();
		for (String name : names) {
			out.put(name, new ArrayList<Integer>());
		}
		for (int i = 0; i < edges.size(); i++) {
			out.get(edges.get(i)[0]).add(i);
		}
		Set<Integer> reversed = new HashSet<Integer>();
		Map<String, Integer> state = new HashMap<String, Integer>(); // 1: 탐색 중, 2: 끝남
		for (String start : names) {
			visit(start, out, edges, state, reversed);
		}
		List<String[]> result = new ArrayList<String[]>();
		for (int i = 0; i < edges.size(); i++) {
			String[] e = edges.get(i);
			result.add(reversed.contains(i) ? new String[] { e[1], e[0] } : e);
		}
		return result;
	}

	private static void visit(String node, Map<String, List<Integer>> out, List<String[]> edges, Map<String, Integer> state, Set<Integer> reversed) {
		if (state.containsKey(node)) {
			return;
		}
		state.put(node, 1);
		for (int i : out.get(node)) {
			String next = edges.get(i)[1];
			Integer s = state.get(next);
			if (s != null && s == 1) {
				reversed.add(i);
			}
			else {
				visit(next, out, edges, state, reversed);
			}
		}
		state.put(node, 2);
	}

	/** 최장 경로 층. 간선이 없는 이름은 0층 끝. 층 안은 모델 순서. */
	private static List<List<String>> layers(List<String> names, Map<String, List<String>> down, Map<String, List<String>> up) {
		Map<String, Integer> layer = new HashMap<String, Integer>();
		int max = 0;
		for (String name : names) {
			max = Math.max(max, layerOf(name, up, layer));
		}
		List<List<String>> layers = new ArrayList<List<String>>();
		for (int i = 0; i <= max; i++) {
			layers.add(new ArrayList<String>());
		}
		List<String> isolated = new ArrayList<String>();
		for (String name : names) {
			if (down.get(name).isEmpty() && up.get(name).isEmpty()) {
				isolated.add(name);
			}
			else {
				layers.get(layer.get(name)).add(name);
			}
		}
		layers.get(0).addAll(isolated);
		return layers;
	}

	private static int layerOf(String name, Map<String, List<String>> up, Map<String, Integer> memo) {
		Integer known = memo.get(name);
		if (known != null) {
			return known;
		}
		int result = 0;
		for (String parent : up.get(name)) {
			result = Math.max(result, layerOf(parent, up, memo) + 1);
		}
		memo.put(name, result);
		return result;
	}

	/** barycenter로 SWEEPS번(아래로, 위로 번갈아) 층 안 순서를 고친다. 같은 값이면 모델 순서. */
	private static void order(List<List<String>> layers, Map<String, List<String>> down, Map<String, List<String>> up, final Map<String, Integer> modelOrder) {
		for (int sweep = 0; sweep < SWEEPS; sweep++) {
			boolean downward = sweep % 2 == 0;
			int from = downward ? 1 : layers.size() - 2;
			int step = downward ? 1 : -1;
			for (int i = from; i >= 0 && i < layers.size(); i += step) {
				List<String> neighborsLayer = layers.get(i - step);
				final Map<String, Double> bary = new HashMap<String, Double>();
				List<String> current = layers.get(i);
				for (int k = 0; k < current.size(); k++) {
					String name = current.get(k);
					List<String> neighbors = downward ? up.get(name) : down.get(name);
					double sum = 0;
					int count = 0;
					for (String n : neighbors) {
						int pos = neighborsLayer.indexOf(n);
						if (pos >= 0) {
							sum += pos;
							count++;
						}
					}
					bary.put(name, count == 0 ? k : sum / count);
				}
				Collections.sort(current, new Comparator<String>() {
					@Override
					public int compare(String a, String b) {
						int c = Double.compare(bary.get(a), bary.get(b));
						return c != 0 ? c : Integer.compare(modelOrder.get(a), modelOrder.get(b));
					}
				});
			}
		}
	}

	private static Map<String, Point> coordinates(List<List<String>> layers, Map<String, int[]> sizes, String direction) {
		boolean horizontal = "LR".equals(direction) || "RL".equals(direction);
		boolean flipped = "BT".equals(direction) || "RL".equals(direction);
		int main = horizontal ? 0 : 1; // 층이 쌓이는 축의 크기 인덱스
		int cross = 1 - main;

		int[] layerThickness = new int[layers.size()];
		int[] layerLength = new int[layers.size()];
		int maxLength = 0;
		for (int i = 0; i < layers.size(); i++) {
			for (String name : layers.get(i)) {
				layerThickness[i] = Math.max(layerThickness[i], sizes.get(name)[main]);
				layerLength[i] += sizes.get(name)[cross];
			}
			layerLength[i] += GAP_IN_LAYER * Math.max(0, layers.get(i).size() - 1);
			maxLength = Math.max(maxLength, layerLength[i]);
		}
		int total = 0;
		for (int i = 0; i < layers.size(); i++) {
			total += layerThickness[i] + (i > 0 ? GAP_BETWEEN_LAYERS : 0);
		}

		Map<String, Point> result = new HashMap<String, Point>();
		int mainPos = 0;
		for (int i = 0; i < layers.size(); i++) {
			int crossPos = (maxLength - layerLength[i]) / 2 / 10 * 10;
			for (String name : layers.get(i)) {
				int[] size = sizes.get(name);
				int m = flipped ? total - mainPos - size[main] : mainPos;
				int x = ORIGIN + (horizontal ? m : crossPos);
				int y = ORIGIN + (horizontal ? crossPos : m);
				result.put(name, new Point(x, y));
				crossPos += size[cross] + GAP_IN_LAYER;
			}
			mainPos += layerThickness[i] + GAP_BETWEEN_LAYERS;
		}
		return result;
	}
}
