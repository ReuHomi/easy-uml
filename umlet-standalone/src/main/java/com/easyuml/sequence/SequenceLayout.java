package com.easyuml.sequence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 변환 결과. specs는 참여자 순서대로 머리 상자·몸통, 그다음 메시지가 문장 순서대로 들어 있다.
 */
public final class SequenceLayout {

	public final List<ElementSpec> specs;
	public final List<SkippedStatement> skipped;

	public SequenceLayout(List<ElementSpec> specs, List<SkippedStatement> skipped) {
		this.specs = Collections.unmodifiableList(new ArrayList<ElementSpec>(specs));
		this.skipped = Collections.unmodifiableList(new ArrayList<SkippedStatement>(skipped));
	}

	/** key가 같은 명세. 없으면 null. */
	public ElementSpec find(String key) {
		for (ElementSpec s : specs) {
			if (s.key.equals(key)) {
				return s;
			}
		}
		return null;
	}

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof SequenceLayout)) {
			return false;
		}
		SequenceLayout l = (SequenceLayout) o;
		return specs.equals(l.specs) && skipped.equals(l.skipped);
	}

	@Override
	public int hashCode() {
		return specs.hashCode();
	}
}
