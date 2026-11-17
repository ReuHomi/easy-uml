package com.easyuml.parser.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 해석 오류 하나. 약속 문서 3절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class ParseError {

	/** 오류 첫 줄. */
	private String message;

	/** 문제가 된 낱말의 원문 위치. 알 수 없으면 null. */
	private SourceRange range;

	/** 그 자리에 올 수 있었던 낱말 종류. 없으면 빈 목록. */
	private List<String> expected;

	/** 실제로 나온 낱말 종류. 없으면 null. */
	private String found;

	public ParseError(String message, SourceRange range, List<String> expected, String found) {
		this.message = message;
		this.range = range;
		this.expected = expected == null ? new ArrayList<String>() : new ArrayList<String>(expected);
		this.found = found;
	}

	public String getMessage() {
		return message;
	}

	public SourceRange getRange() {
		return range;
	}

	public List<String> getExpected() {
		if (expected == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(expected);
	}

	public String getFound() {
		return found;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof ParseError)) {
			return false;
		}
		ParseError other = (ParseError) obj;
		return Objects.equals(message, other.message)
				&& Objects.equals(range, other.range)
				&& getExpected().equals(other.getExpected())
				&& Objects.equals(found, other.found);
	}

	@Override
	public int hashCode() {
		return Objects.hash(message, range, getExpected(), found);
	}

	@Override
	public String toString() {
		return "ParseError{message=" + message
				+ ", range=" + range
				+ ", expected=" + getExpected()
				+ ", found=" + found
				+ "}";
	}
}
