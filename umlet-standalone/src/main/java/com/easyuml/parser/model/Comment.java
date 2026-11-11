package com.easyuml.parser.model;

import java.util.Objects;

/**
 * {@code %%} 주석 줄 하나. 약속 문서 6절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class Comment {

	/** 줄 원문에서 앞뒤 공백만 뺀 글. {@code %%}를 포함한다. */
	private String text;

	/** 주석 줄. */
	private SourceRange range;

	public Comment(String text, SourceRange range) {
		this.text = text;
		this.range = range;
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
		if (!(obj instanceof Comment)) {
			return false;
		}
		Comment other = (Comment) obj;
		return Objects.equals(text, other.text)
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(text, range);
	}

	@Override
	public String toString() {
		return "Comment{text=" + text
				+ ", range=" + range
				+ "}";
	}
}
