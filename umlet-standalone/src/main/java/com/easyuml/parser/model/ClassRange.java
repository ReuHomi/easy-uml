package com.easyuml.parser.model;

import java.util.Objects;

/**
 * 클래스 하나의 원문 위치들. 약속 문서 4절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class ClassRange {

	/** {@code class Animal} 부분. 선언이 없으면 null. */
	private SourceRange head;

	/** 클래스 문장 전체. 블록이 있으면 닫는 중괄호까지. 선언이 없으면 null. */
	private SourceRange statement;

	public ClassRange(SourceRange head, SourceRange statement) {
		this.head = head;
		this.statement = statement;
	}

	public SourceRange getHead() {
		return head;
	}

	public SourceRange getStatement() {
		return statement;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof ClassRange)) {
			return false;
		}
		ClassRange other = (ClassRange) obj;
		return Objects.equals(head, other.head)
				&& Objects.equals(statement, other.statement);
	}

	@Override
	public int hashCode() {
		return Objects.hash(head, statement);
	}

	@Override
	public String toString() {
		return "ClassRange{head=" + head
				+ ", statement=" + statement
				+ "}";
	}
}
