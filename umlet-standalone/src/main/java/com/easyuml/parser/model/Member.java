package com.easyuml.parser.model;

import java.util.Objects;

/**
 * 클래스 멤버 하나. 약속 문서 4절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class Member {

	/** {@code "field"} 또는 {@code "method"} (약속 문서 4절). */
	private String kind;

	/** {@code "+"}, {@code "-"}, {@code "#"}, {@code "~"} 또는 {@code ""} (약속 문서 4절). */
	private String visibility;

	/** 원문 그대로의 멤버 글. 앞뒤 공백만 뺀다. */
	private String text;

	/** 블록 안 멤버는 그 줄, {@code Dog : +bark()} 형태는 문장 전체. */
	private SourceRange range;

	public Member(String kind, String visibility, String text, SourceRange range) {
		this.kind = kind;
		this.visibility = visibility;
		this.text = text;
		this.range = range;
	}

	public String getKind() {
		return kind;
	}

	public String getVisibility() {
		return visibility;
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
		if (!(obj instanceof Member)) {
			return false;
		}
		Member other = (Member) obj;
		return Objects.equals(kind, other.kind)
				&& Objects.equals(visibility, other.visibility)
				&& Objects.equals(text, other.text)
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(kind, visibility, text, range);
	}

	@Override
	public String toString() {
		return "Member{kind=" + kind
				+ ", visibility=" + visibility
				+ ", text=" + text
				+ ", range=" + range
				+ "}";
	}
}
