package com.easyuml.parser.model;

import java.util.Objects;

/**
 * 관계 하나. 약속 문서 4절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class Relation {

	/** 코드에 나온 순서. 0부터 센다. */
	private int index;

	/** 코드 왼쪽의 클래스 이름. */
	private String from;

	/** 코드 오른쪽의 클래스 이름. */
	private String to;

	/** {@code "none"}, {@code "extension"}, {@code "composition"}, {@code "aggregation"}, {@code "dependency"}, {@code "lollipop"} 중 하나 (약속 문서 4절). */
	private String fromEnd;

	/** fromEnd와 같은 값 목록 (약속 문서 4절). */
	private String toEnd;

	/** {@code "solid"} 또는 {@code "dotted"} (약속 문서 4절). */
	private String line;

	/** 관계 이름. 없으면 null. */
	private String label;

	/** 왼쪽 다중성. 없으면 null. */
	private String fromCardinality;

	/** 오른쪽 다중성. 없으면 null. */
	private String toCardinality;

	/** 관계 문장 전체. */
	private SourceRange range;

	public Relation(int index, String from, String to, String fromEnd, String toEnd, String line, String label, String fromCardinality, String toCardinality, SourceRange range) {
		this.index = index;
		this.from = from;
		this.to = to;
		this.fromEnd = fromEnd;
		this.toEnd = toEnd;
		this.line = line;
		this.label = label;
		this.fromCardinality = fromCardinality;
		this.toCardinality = toCardinality;
		this.range = range;
	}

	public int getIndex() {
		return index;
	}

	public String getFrom() {
		return from;
	}

	public String getTo() {
		return to;
	}

	public String getFromEnd() {
		return fromEnd;
	}

	public String getToEnd() {
		return toEnd;
	}

	public String getLine() {
		return line;
	}

	public String getLabel() {
		return label;
	}

	public String getFromCardinality() {
		return fromCardinality;
	}

	public String getToCardinality() {
		return toCardinality;
	}

	public SourceRange getRange() {
		return range;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof Relation)) {
			return false;
		}
		Relation other = (Relation) obj;
		return index == other.index
				&& Objects.equals(from, other.from)
				&& Objects.equals(to, other.to)
				&& Objects.equals(fromEnd, other.fromEnd)
				&& Objects.equals(toEnd, other.toEnd)
				&& Objects.equals(line, other.line)
				&& Objects.equals(label, other.label)
				&& Objects.equals(fromCardinality, other.fromCardinality)
				&& Objects.equals(toCardinality, other.toCardinality)
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(index, from, to, fromEnd, toEnd, line, label, fromCardinality, toCardinality, range);
	}

	@Override
	public String toString() {
		return "Relation{index=" + index
				+ ", from=" + from
				+ ", to=" + to
				+ ", fromEnd=" + fromEnd
				+ ", toEnd=" + toEnd
				+ ", line=" + line
				+ ", label=" + label
				+ ", fromCardinality=" + fromCardinality
				+ ", toCardinality=" + toCardinality
				+ ", range=" + range
				+ "}";
	}
}
