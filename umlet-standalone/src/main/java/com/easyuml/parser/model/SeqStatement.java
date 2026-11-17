package com.easyuml.parser.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 시퀀스 문장 하나. type에 따라 쓰는 칸이 다르다(약속 문서 5절). 쓰지 않는 칸은 null 또는 빈 목록이다.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class SeqStatement {

	/** {@code "message"}, {@code "activate"}, {@code "deactivate"}, {@code "note"}, {@code "blockStart"}, {@code "blockDivider"}, {@code "blockEnd"} 중 하나 (약속 문서 5절). */
	private String type;

	/** message: 보내는 참여자 이름. */
	private String from;

	/** message: 받는 참여자 이름. */
	private String to;

	/** message: 약속 문서 5절 lineType 표의 값 또는 {@code "type_<번호>"}. */
	private String lineType;

	/** message·note·blockStart·blockDivider: 글. */
	private String text;

	/** activate·deactivate: 참여자 이름. */
	private String participant;

	/** note: {@code "leftOf"}, {@code "rightOf"}, {@code "over"} 중 하나 (약속 문서 5절). */
	private String placement;

	/** note: 대상 참여자 이름들. */
	private List<String> participants;

	/** blockStart·blockDivider·blockEnd: {@code "loop"}, {@code "alt"}, {@code "opt"}, {@code "par"}, {@code "par_over"}, {@code "critical"}, {@code "break"}, {@code "rect"} 중 하나 (약속 문서 5절). */
	private String block;

	/** 문장의 원문 위치. */
	private SourceRange range;

	public SeqStatement(String type, String from, String to, String lineType, String text, String participant, String placement, List<String> participants, String block, SourceRange range) {
		this.type = type;
		this.from = from;
		this.to = to;
		this.lineType = lineType;
		this.text = text;
		this.participant = participant;
		this.placement = placement;
		this.participants = participants == null ? new ArrayList<String>() : new ArrayList<String>(participants);
		this.block = block;
		this.range = range;
	}

	public String getType() {
		return type;
	}

	public String getFrom() {
		return from;
	}

	public String getTo() {
		return to;
	}

	public String getLineType() {
		return lineType;
	}

	public String getText() {
		return text;
	}

	public String getParticipant() {
		return participant;
	}

	public String getPlacement() {
		return placement;
	}

	public List<String> getParticipants() {
		if (participants == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(participants);
	}

	public String getBlock() {
		return block;
	}

	public SourceRange getRange() {
		return range;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof SeqStatement)) {
			return false;
		}
		SeqStatement other = (SeqStatement) obj;
		return Objects.equals(type, other.type)
				&& Objects.equals(from, other.from)
				&& Objects.equals(to, other.to)
				&& Objects.equals(lineType, other.lineType)
				&& Objects.equals(text, other.text)
				&& Objects.equals(participant, other.participant)
				&& Objects.equals(placement, other.placement)
				&& getParticipants().equals(other.getParticipants())
				&& Objects.equals(block, other.block)
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(type, from, to, lineType, text, participant, placement, getParticipants(), block, range);
	}

	@Override
	public String toString() {
		return "SeqStatement{type=" + type
				+ ", from=" + from
				+ ", to=" + to
				+ ", lineType=" + lineType
				+ ", text=" + text
				+ ", participant=" + participant
				+ ", placement=" + placement
				+ ", participants=" + getParticipants()
				+ ", block=" + block
				+ ", range=" + range
				+ "}";
	}
}
