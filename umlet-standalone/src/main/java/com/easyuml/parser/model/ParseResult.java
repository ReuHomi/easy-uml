package com.easyuml.parser.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 파서 결과 전체. 약속 문서 3절.
 *
 * <ul>
 * <li>ok가 true이고 kind가 {@code "class"}이면 classModel만 null이 아니다.</li>
 * <li>ok가 true이고 kind가 {@code "sequence"}이면 sequenceModel만 null이 아니다.</li>
 * <li>ok가 false이면 kind, classModel, sequenceModel은 null이고 errors는 1개 이상이다.</li>
 * </ul>
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class ParseResult {

	/** 약속 문서의 판 번호. 지금은 1. */
	private int schema;

	/** 해석 성공 여부. */
	private boolean ok;

	/** {@code "class"}, {@code "sequence"} 또는 null(실패) (약속 문서 3절). */
	private String kind;

	/** 오류 목록. 성공이면 빈 목록. */
	private List<ParseError> errors;

	/** kind가 class일 때의 결과. */
	private ClassModel classModel;

	/** kind가 sequence일 때의 결과. */
	private SequenceModel sequenceModel;

	public ParseResult(int schema, boolean ok, String kind, List<ParseError> errors, ClassModel classModel, SequenceModel sequenceModel) {
		this.schema = schema;
		this.ok = ok;
		this.kind = kind;
		this.errors = errors == null ? new ArrayList<ParseError>() : new ArrayList<ParseError>(errors);
		this.classModel = classModel;
		this.sequenceModel = sequenceModel;
	}

	public int getSchema() {
		return schema;
	}

	public boolean isOk() {
		return ok;
	}

	public String getKind() {
		return kind;
	}

	public List<ParseError> getErrors() {
		if (errors == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(errors);
	}

	public ClassModel getClassModel() {
		return classModel;
	}

	public SequenceModel getSequenceModel() {
		return sequenceModel;
	}

	/**
	 * Purpose:  파서가 해석하지 못했을 때 돌려줄 실패 결과를 만든다.
	 * Requires: message != null
	 * Ensures:  result.schema == 1 && !result.ok && result.kind == null
	 *           && result.classModel == null && result.sequenceModel == null
	 *           && result.errors.size() == 1 && result.errors[0].message == message
	 *           && result.errors[0].range == null && result.errors[0].expected.isEmpty()
	 *           && result.errors[0].found == null
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md 3절
	 */
	public static ParseResult failure(String message) {
		ParseError error = new ParseError(message, null, null, null);
		return new ParseResult(1, false, null, Collections.singletonList(error), null, null);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof ParseResult)) {
			return false;
		}
		ParseResult other = (ParseResult) obj;
		return schema == other.schema
				&& ok == other.ok
				&& Objects.equals(kind, other.kind)
				&& getErrors().equals(other.getErrors())
				&& Objects.equals(classModel, other.classModel)
				&& Objects.equals(sequenceModel, other.sequenceModel);
	}

	@Override
	public int hashCode() {
		return Objects.hash(schema, ok, kind, getErrors(), classModel, sequenceModel);
	}

	@Override
	public String toString() {
		return "ParseResult{schema=" + schema
				+ ", ok=" + ok
				+ ", kind=" + kind
				+ ", errors=" + getErrors()
				+ ", classModel=" + classModel
				+ ", sequenceModel=" + sequenceModel
				+ "}";
	}
}
