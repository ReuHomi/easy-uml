package com.easyuml.parser.model;

import java.util.Objects;

/**
 * namespace 블록 하나. 약속 문서 4절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class NamespaceBlock {

	/** namespace 이름. */
	private String name;

	/** 블록 전체. */
	private SourceRange range;

	public NamespaceBlock(String name, SourceRange range) {
		this.name = name;
		this.range = range;
	}

	public String getName() {
		return name;
	}

	public SourceRange getRange() {
		return range;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof NamespaceBlock)) {
			return false;
		}
		NamespaceBlock other = (NamespaceBlock) obj;
		return Objects.equals(name, other.name)
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(name, range);
	}

	@Override
	public String toString() {
		return "NamespaceBlock{name=" + name
				+ ", range=" + range
				+ "}";
	}
}
