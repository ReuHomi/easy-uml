package com.easyuml.parser.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 시퀀스 다이어그램 해석 결과. 약속 문서 5절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class SequenceModel {

	/** 처음 나온 순서의 참여자 목록. */
	private List<Participant> participants;

	/** 코드 순서(곧 시간 순서)의 문장 목록. */
	private List<SeqStatement> statements;

	/** 주석 목록 (약속 문서 6절). */
	private List<Comment> comments;

	/** 미지원 기능 목록 (약속 문서 7절). */
	private List<Unsupported> unsupported;

	public SequenceModel(List<Participant> participants, List<SeqStatement> statements, List<Comment> comments, List<Unsupported> unsupported) {
		this.participants = participants == null ? new ArrayList<Participant>() : new ArrayList<Participant>(participants);
		this.statements = statements == null ? new ArrayList<SeqStatement>() : new ArrayList<SeqStatement>(statements);
		this.comments = comments == null ? new ArrayList<Comment>() : new ArrayList<Comment>(comments);
		this.unsupported = unsupported == null ? new ArrayList<Unsupported>() : new ArrayList<Unsupported>(unsupported);
	}

	public List<Participant> getParticipants() {
		if (participants == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(participants);
	}

	public List<SeqStatement> getStatements() {
		if (statements == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(statements);
	}

	public List<Comment> getComments() {
		if (comments == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(comments);
	}

	public List<Unsupported> getUnsupported() {
		if (unsupported == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(unsupported);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof SequenceModel)) {
			return false;
		}
		SequenceModel other = (SequenceModel) obj;
		return getParticipants().equals(other.getParticipants())
				&& getStatements().equals(other.getStatements())
				&& getComments().equals(other.getComments())
				&& getUnsupported().equals(other.getUnsupported());
	}

	@Override
	public int hashCode() {
		return Objects.hash(getParticipants(), getStatements(), getComments(), getUnsupported());
	}

	@Override
	public String toString() {
		return "SequenceModel{participants=" + getParticipants()
				+ ", statements=" + getStatements()
				+ ", comments=" + getComments()
				+ ", unsupported=" + getUnsupported()
				+ "}";
	}
}
