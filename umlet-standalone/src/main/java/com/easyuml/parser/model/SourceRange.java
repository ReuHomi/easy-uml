package com.easyuml.parser.model;

import java.util.Objects;

/**
 * 원문 위치의 범위. 끝은 포함하지 않는다. 약속 문서 2절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class SourceRange {

	/** 범위의 시작(포함). */
	private SourcePos start;

	/** 범위의 끝(미포함). */
	private SourcePos end;

	public SourceRange(SourcePos start, SourcePos end) {
		this.start = start;
		this.end = end;
	}

	public SourcePos getStart() {
		return start;
	}

	public SourcePos getEnd() {
		return end;
	}

	/**
	 * Purpose:  원문에서 이 범위의 글을 꺼낸다.
	 * Requires: 0 <= start.offset <= end.offset <= source.length()   (offset 0부터, UTF-16 단위, end 미포함)
	 * Ensures:  result == source.substring(start.offset, end.offset)
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md 2절
	 */
	public String textOf(String source) {
		return source.substring(start.getOffset(), end.getOffset());
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof SourceRange)) {
			return false;
		}
		SourceRange other = (SourceRange) obj;
		return Objects.equals(start, other.start)
				&& Objects.equals(end, other.end);
	}

	@Override
	public int hashCode() {
		return Objects.hash(start, end);
	}

	@Override
	public String toString() {
		return "SourceRange{start=" + start
				+ ", end=" + end
				+ "}";
	}
}
