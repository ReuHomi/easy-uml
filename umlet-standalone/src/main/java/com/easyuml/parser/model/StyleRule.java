package com.easyuml.parser.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 색 관련 문장 하나. 약속 문서 4절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class StyleRule {

	/** {@code "style"}, {@code "classDef"}, {@code "cssClass"} 중 하나 (약속 문서 4절). */
	private String kind;

	/** style이면 대상 클래스, classDef이면 스타일 이름, cssClass이면 대상 클래스들. */
	private List<String> targets;

	/** 문장 원문. */
	private String text;

	/** 문장 전체. */
	private SourceRange range;

	public StyleRule(String kind, List<String> targets, String text, SourceRange range) {
		this.kind = kind;
		this.targets = targets == null ? new ArrayList<String>() : new ArrayList<String>(targets);
		this.text = text;
		this.range = range;
	}

	public String getKind() {
		return kind;
	}

	public List<String> getTargets() {
		if (targets == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(targets);
	}

	public String getText() {
		return text;
	}

	public SourceRange getRange() {
		return range;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof StyleRule)) {
			return false;
		}
		StyleRule other = (StyleRule) obj;
		return Objects.equals(kind, other.kind)
				&& getTargets().equals(other.getTargets())
				&& Objects.equals(text, other.text)
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(kind, getTargets(), text, range);
	}

	@Override
	public String toString() {
		return "StyleRule{kind=" + kind
				+ ", targets=" + getTargets()
				+ ", text=" + text
				+ ", range=" + range
				+ "}";
	}
}
