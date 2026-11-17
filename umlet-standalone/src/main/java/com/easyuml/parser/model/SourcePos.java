package com.easyuml.parser.model;

import java.util.Objects;

/**
 * 원문 위치의 한 점. 약속 문서 2절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class SourcePos {

	/** 줄 번호. 1부터 센다. */
	private int line;

	/** 줄 안의 칸 번호. 0부터 센다. UTF-16 단위. */
	private int col;

	/** 원문 맨 처음부터 센 글자 순번. 0부터 센다. 줄바꿈도 한 글자다. UTF-16 단위. */
	private int offset;

	public SourcePos(int line, int col, int offset) {
		this.line = line;
		this.col = col;
		this.offset = offset;
	}

	public int getLine() {
		return line;
	}

	public int getCol() {
		return col;
	}

	public int getOffset() {
		return offset;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof SourcePos)) {
			return false;
		}
		SourcePos other = (SourcePos) obj;
		return line == other.line
				&& col == other.col
				&& offset == other.offset;
	}

	@Override
	public int hashCode() {
		return Objects.hash(line, col, offset);
	}

	@Override
	public String toString() {
		return "SourcePos{line=" + line
				+ ", col=" + col
				+ ", offset=" + offset
				+ "}";
	}
}
