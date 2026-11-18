package com.easyuml.sequence;

import com.easyuml.parser.model.SourceRange;

/**
 * 그리지 않은 문장. type은 모델의 문장 type, range는 그 문장의 원문 위치(약속 §2).
 */
public final class SkippedStatement {

	public final String type;
	public final SourceRange range;

	public SkippedStatement(String type, SourceRange range) {
		this.type = type;
		this.range = range;
	}

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof SkippedStatement)) {
			return false;
		}
		SkippedStatement s = (SkippedStatement) o;
		return type.equals(s.type) && (range == null ? s.range == null : range.equals(s.range));
	}

	@Override
	public int hashCode() {
		return type.hashCode();
	}

	@Override
	public String toString() {
		return type;
	}
}
