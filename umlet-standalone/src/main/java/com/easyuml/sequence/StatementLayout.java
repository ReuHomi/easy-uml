package com.easyuml.sequence;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.SeqStatement;

/** 머리 상자에서 시작해 세로 커서를 진행하며 몸통과 문장 요소를 배치한다. */
final class StatementLayout {

	private static final int BODY_WIDTH = 20;
	private static final int ROW = 40;
	private static final int HALF_ROW = 20;
	private static final int SHORT_OFFSET = 10;
	private static final int ACTIVATION_MIN_HEIGHT = 20;

	final Map<String, Rectangle> bodies = new HashMap<String, Rectangle>();
	final ElementSpec[] elements;
	final List<SkippedStatement> skipped = new ArrayList<SkippedStatement>();

	private final Map<String, Deque<Activation>> active = new HashMap<String, Deque<Activation>>();
	private final Deque<Block> blocks = new ArrayDeque<Block>();
	private final Map<String, Rectangle> headers;
	private final TextMeasurer measurer;
	private int y;
	private Integer lastMessageY;
	/** 끝난 활성 상자 아래 끝의 최댓값(확대 100% 기준 절대 y). 없으면 Integer.MIN_VALUE */
	private int activationBottom = Integer.MIN_VALUE;

	private StatementLayout(int size, Map<String, Rectangle> headers, TextMeasurer measurer) {
		elements = new ElementSpec[size];
		this.headers = headers;
		this.measurer = measurer;
	}

	/**
	 * Requires: headers는 참여자 이름별 머리 상자 bounds. message의 from·to는 headers에 있음.
	 *           좌표·크기는 확대 100% 기준 절대 px, statements는 문장 순서.
	 *           notes는 statements와 같은 길이, 그릴 note 자리만 크기가 계산되어 있음.
	 * Ensures:  몸통은 머리 상자 아래에서 시작해 max(마지막 커서 + 20, 가장 낮은 활성 상자 아래 끝 + 10)에 끝난다.
	 *           (활성 상자 아래 끝 <= 몸통 아래 끝)
	 *           elements[i]는 i번째 문장이 만든 요소 또는 null. skipped는 문장 순서.
	 * Effects:  measurer로 묶음 이름표의 줄 너비를 읽는다.
	 */
	static StatementLayout draw(List<SeqStatement> statements, SequenceNote[] notes, Map<String, Rectangle> headers, TextMeasurer measurer) {
		StatementLayout layout = new StatementLayout(statements.size(), headers, measurer);
		int base = headers.isEmpty() ? 0 : Integer.MIN_VALUE;
		for (Map.Entry<String, Rectangle> entry : headers.entrySet()) {
			Rectangle header = entry.getValue();
			int top = header.getY2();
			base = Math.max(base, top);
			layout.bodies.put(entry.getKey(), new Rectangle(header.getX() + (header.getWidth() - BODY_WIDTH) / 2, top, BODY_WIDTH, 0));
		}
		layout.y = base + HALF_ROW;
		for (int i = 0; i < statements.size(); i++) {
			SeqStatement s = statements.get(i);
			if (!layout.drawStatement(i, s, notes[i])) {
				layout.skipped.add(new SkippedStatement(s.getType(), s.getRange()));
			}
		}
		while (!layout.blocks.isEmpty()) {
			layout.finishBlock(layout.blocks.pop(), layout.y + SHORT_OFFSET);
		}
		for (Deque<Activation> stack : layout.active.values()) {
			for (Activation activation : stack) {
				layout.finishActivation(activation, layout.y);
			}
		}
		int bottom = Math.max(layout.y + HALF_ROW, layout.activationBottom + SHORT_OFFSET);
		for (Rectangle body : layout.bodies.values()) {
			body.setHeight(bottom - body.getY());
		}
		return layout;
	}

	/**
	 * Requires: i는 문장 목록의 0부터 센 위치. 앞 문장까지 처리한 상태.
	 * Ensures:  그릴 문장은 문장별 규칙에 따라 처리하고 true, 건너뛸 문장은 false.
	 * Effects:  확대 100% 기준 절대 px 커서와 열린 막대·묶음 및 요소 목록을 갱신한다.
	 */
	private boolean drawStatement(int i, SeqStatement s, SequenceNote note) {
		if (s.getType() == null) {
			return false;
		}
		switch (s.getType()) {
			case "message":
				lastMessageY = y + HALF_ROW;
				elements[i] = MessageRouter.route("message:" + i, bodies.get(s.getFrom()), bodies.get(s.getTo()),
						s.getFrom().equals(s.getTo()), lastMessageY, s.getLineType(), s.getText());
				includeInBlock(headers.get(s.getFrom()));
				includeInBlock(headers.get(s.getTo()));
				includeInBlock(elements[i].getBounds());
				y += ROW;
				return true;
			case "activate":
				Rectangle body = bodies.get(s.getParticipant());
				if (body == null) {
					return false;
				}
				Deque<Activation> opened = active.computeIfAbsent(s.getParticipant(), name -> new ArrayDeque<Activation>());
				int top = lastMessageY == null ? y + SHORT_OFFSET : lastMessageY;
				Rectangle bounds = new Rectangle(body.getX() + SHORT_OFFSET * opened.size(), top, BODY_WIDTH, 0);
				opened.push(new Activation(i, bounds, s.getParticipant()));
				includeInBlock(headers.get(s.getParticipant()));
				includeInBlock(bounds);
				return true;
			case "deactivate":
				includeInBlock(headers.get(s.getParticipant()));
				Deque<Activation> closing = active.get(s.getParticipant());
				if (closing == null || closing.isEmpty()) {
					return false;
				}
				Activation activation = closing.pop();
				finishActivation(activation, lastMessageY == null ? activation.bounds.getY() : lastMessageY);
				return true;
			case "blockStart":
				if ("rect".equals(s.getBlock())) {
					return false;
				}
				String name = blockName(s.getBlock());
				blocks.push(new Block(i, y + SHORT_OFFSET, name, blockLabel(name, s.getText())));
				y += ROW;
				return true;
			case "blockDivider":
				if (!matchesOpenBlock(s.getBlock())) {
					return false;
				}
				blocks.peek().dividers.add(new Divider(i, y + SHORT_OFFSET, blockLabel("", s.getText())));
				y += ROW;
				return true;
			case "blockEnd":
				if (!matchesOpenBlock(s.getBlock())) {
					return false;
				}
				finishBlock(blocks.pop(), y + SHORT_OFFSET);
				y += HALF_ROW;
				return true;
			case "note":
				if (note == null) {
					return false;
				}
				for (String participant : s.getParticipants()) {
					includeInBlock(headers.get(participant));
				}
				elements[i] = note.draw(i, y + SHORT_OFFSET, bodies);
				includeInBlock(elements[i].getBounds());
				y += note.height + HALF_ROW;
				return true;
			default:
				return false;
		}
	}

	private static String blockName(String block) {
		if ("par_over".equals(block)) {
			return "par";
		}
		return block == null ? "" : block;
	}

	private boolean matchesOpenBlock(String block) {
		return !blocks.isEmpty() && !"rect".equals(block) && blocks.peek().name.equals(blockName(block));
	}

	private static String blockLabel(String prefix, String text) {
		if (text == null || text.isEmpty()) {
			return prefix;
		}
		return (prefix.isEmpty() ? "" : prefix + " ") + "[" + text + "]";
	}

	/**
	 * Requires: bounds는 확대 100% 기준 절대 px 또는 null.
	 * Ensures:  bounds와 열린 묶음이 있으면 그 가로 범위를 가장 안쪽 묶음에 합친다.
	 * Effects:  가장 안쪽 묶음의 가로 범위를 갱신한다.
	 */
	private void includeInBlock(Rectangle bounds) {
		if (bounds != null && !blocks.isEmpty()) {
			blocks.peek().include(bounds);
		}
	}

	/**
	 * Requires: block의 안쪽 묶음은 계산을 마쳤다. bottom은 확대 100% 기준 절대 y.
	 * Ensures:  틀은 합친 가로 범위의 양끝에 10px 여백을 두고, 너비는 이름표 너비 + 40px 이상.
	 *           구분선은 틀의 양 변을 잇는다. 상대점은 각 구분선 bounds의 왼쪽 위 기준.
	 * Effects:  measurer로 이름표 너비를 읽고, elements와 바깥 묶음의 가로 범위를 갱신한다.
	 */
	private void finishBlock(Block block, int bottom) {
		if (block.left > block.right) {
			for (Rectangle header : headers.values()) {
				block.include(header);
			}
		}
		if (block.left > block.right) {
			block.left = SequenceLayouter.ORIGIN_X;
			block.right = block.left;
		}
		double labelWidth = 0;
		for (String line : block.label.split("\r?\n", -1)) {
			labelWidth = Math.max(labelWidth, measurer.width(line));
		}
		int width = Math.max(block.right - block.left + 20, Grid.up10(labelWidth + 40));
		Rectangle frame = new Rectangle(block.left - 10, block.top, width, bottom - block.top);
		elements[block.index] = new ElementSpec("frame:" + block.index, ElementId.UMLFrame, frame, PanelText.escape(block.label) + "\nlayer=-1", "");
		includeInBlock(frame);

		for (Divider divider : block.dividers) {
			Rectangle bounds = new Rectangle(frame.getX() - 10, divider.y - 20, width + 20, 30);
			String panel = divider.label.isEmpty() ? "lt=." : "lt=.\n" + PanelText.escape(divider.label);
			String points = "10.0;20.0;" + (width + 10) + ".0;20.0";
			elements[divider.index] = new ElementSpec("divider:" + divider.index, ElementId.Relation, bounds, panel, points);
		}
	}

	/**
	 * Requires: activation은 열린 막대. bottom은 확대 100% 기준 절대 y.
	 * Ensures:  막대의 높이 == max(20, bottom − 위), 폭 == 20.
	 *           막대의 패널 글 == PanelText.withParticipantGroup("bg=#ffffff\nlayer=1", activation.participant).
	 * Effects:  막대 높이를 정하고 elements의 activate 문장 위치에 명세를 넣는다. activationBottom을 갱신한다.
	 */
	private void finishActivation(Activation activation, int bottom) {
		Rectangle bounds = activation.bounds;
		bounds.setHeight(Math.max(ACTIVATION_MIN_HEIGHT, bottom - bounds.getY()));
		activationBottom = Math.max(activationBottom, bounds.getY2());
		String panel = PanelText.withParticipantGroup("bg=#ffffff\nlayer=1", activation.participant);
		elements[activation.index] = new ElementSpec("activation:" + activation.index, ElementId.UMLGeneric, bounds, panel, "");
	}

	private static final class Activation {
		private final int index;
		private final Rectangle bounds;
		private final String participant;

		private Activation(int index, Rectangle bounds, String participant) {
			this.index = index;
			this.bounds = bounds;
			this.participant = participant;
		}
	}

	private static final class Block {
		private final int index;
		private final int top;
		private final String name;
		private final String label;
		private final List<Divider> dividers = new ArrayList<Divider>();
		private int left = Integer.MAX_VALUE;
		private int right = Integer.MIN_VALUE;

		private Block(int index, int top, String name, String label) {
			this.index = index;
			this.top = top;
			this.name = name;
			this.label = label;
		}

		/**
		 * Requires: bounds는 확대 100% 기준 절대 px.
		 * Ensures:  left == min(이전 left, bounds.x), right == max(이전 right, bounds.x + bounds.w).
		 * Effects:  이 묶음의 가로 범위를 갱신한다.
		 */
		private void include(Rectangle bounds) {
			left = Math.min(left, bounds.getX());
			right = Math.max(right, bounds.getX2());
		}
	}

	private static final class Divider {
		private final int index;
		private final int y;
		private final String label;

		private Divider(int index, int y, String label) {
			this.index = index;
			this.y = y;
			this.label = label;
		}
	}
}
