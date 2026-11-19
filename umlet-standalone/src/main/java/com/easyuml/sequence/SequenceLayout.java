package com.easyuml.sequence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.easyuml.classdiagram.ElementSpec;

/**
 * 변환 결과. specs는 참여자 순서대로 머리 상자·몸통, 그다음 메시지가 문장 순서대로 들어 있다.
 * ElementSpec은 class와 같은 형식이라 캔버스 적용 단계(app)가 같은 방식으로 다룬다.
 */
public final class SequenceLayout {

	public final List<ElementSpec> specs;
	public final List<SkippedStatement> skipped;

	public SequenceLayout(List<ElementSpec> specs, List<SkippedStatement> skipped) {
		this.specs = Collections.unmodifiableList(new ArrayList<ElementSpec>(specs));
		this.skipped = Collections.unmodifiableList(new ArrayList<SkippedStatement>(skipped));
	}

	/**
	 * Requires: 없음
	 * Ensures:  result == specs
	 * Effects:  없음
	 */
	public List<ElementSpec> getElements() {
		return specs;
	}

	/** key가 같은 명세. 없으면 null. */
	public ElementSpec find(String key) {
		for (ElementSpec s : specs) {
			if (s.getKey().equals(key)) {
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
		if (specs.size() != l.specs.size() || !skipped.equals(l.skipped)) {
			return false;
		}
		for (int i = 0; i < specs.size(); i++) {
			if (!sameSpec(specs.get(i), l.specs.get(i))) {
				return false;
			}
		}
		return true;
	}

	@Override
	public int hashCode() {
		int h = skipped.hashCode();
		for (ElementSpec s : specs) {
			h = 31 * h + s.getKey().hashCode();
		}
		return h;
	}

	private static boolean sameSpec(ElementSpec a, ElementSpec b) {
		return a.getKey().equals(b.getKey()) && a.getId() == b.getId() && a.getBounds().equals(b.getBounds())
				&& a.getPanelAttributes().equals(b.getPanelAttributes()) && a.getAdditionalAttributes().equals(b.getAdditionalAttributes());
	}
}
