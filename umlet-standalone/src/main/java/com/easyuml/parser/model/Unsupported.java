package com.easyuml.parser.model;

import java.util.Objects;

/**
 * 해석은 됐지만 1차 범위에서 그리지 않는 기능 하나. 약속 문서 7절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class Unsupported {

	/** 클래스: {@code note}, {@code click}. 시퀀스: {@code box}, {@code create}, {@code destroy}, {@code links}, {@code link}, {@code properties}, {@code details}, {@code autonumber} (약속 문서 7절). */
	private String feature;

	/** 그 기능의 원문 위치. */
	private SourceRange range;

	public Unsupported(String feature, SourceRange range) {
		this.feature = feature;
		this.range = range;
	}

	public String getFeature() {
		return feature;
	}

	public SourceRange getRange() {
		return range;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof Unsupported)) {
			return false;
		}
		Unsupported other = (Unsupported) obj;
		return Objects.equals(feature, other.feature)
				&& Objects.equals(range, other.range);
	}

	@Override
	public int hashCode() {
		return Objects.hash(feature, range);
	}

	@Override
	public String toString() {
		return "Unsupported{feature=" + feature
				+ ", range=" + range
				+ "}";
	}
}
