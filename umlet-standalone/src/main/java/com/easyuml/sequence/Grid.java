package com.easyuml.sequence;

final class Grid {

	private Grid() {}

	/** v 이상인 가장 작은 step의 배수 (step > 0) */
	static int up(double v, int step) {
		return (int) Math.ceil(v / step - 1e-9) * step;
	}

	static int up10(double v) {
		return up(v, 10);
	}
}
