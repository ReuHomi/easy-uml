package com.easyuml.parser.model;

import java.util.Objects;

/**
 * 시퀀스 참여자 하나. 약속 문서 5절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class Participant {

	/** 코드 안의 이름. */
	private String name;

	/** 화면에 보일 이름. */
	private String label;

	/** {@code "participant"} 또는 {@code "actor"} (약속 문서 5절). */
	private String type;

	/** participant·actor 문장으로 선언했으면 true. */
	private boolean declared;

	/** 선언 문장. 선언이 없으면 처음 나온 메시지 문장. */
	private SourceRange range;

	public Participant(String name, String label, String type, boolean declared, SourceRange range) {
		this.name = name;
		this.label = label;
		this.type = type;
		this.declared = declared;
		this.range = range;
	}

	public String getName() {
		return name;
	}

	public String getLabel() {
		return label;
	}

	public String getType() {
		return type;
	}

	public boolean isDeclared() {
		return declared;
	}

	public SourceRange getRange() {
		return range;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof Participant)) {
			return false;
		}
		Participant other = (Participant) obj;
		return Objects.equals(name, other.name)
				&& Objects.equals(label, other.label)
				&& Objects.equals(type, other.type)
				&& declared == other.declared
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(name, label, type, declared, range);
	}

	@Override
	public String toString() {
		return "Participant{name=" + name
				+ ", label=" + label
				+ ", type=" + type
				+ ", declared=" + declared
				+ ", range=" + range
				+ "}";
	}
}
