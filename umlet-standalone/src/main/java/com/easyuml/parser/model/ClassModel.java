package com.easyuml.parser.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 클래스 다이어그램 해석 결과. 약속 문서 4절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class ClassModel {

	/** {@code "TB"}, {@code "BT"}, {@code "RL"}, {@code "LR"} 또는 null (약속 문서 4절). */
	private String direction;

	/** Mermaid가 처음 만난 순서의 클래스 목록. */
	private List<ClassNode> classes;

	/** 코드 순서의 관계 목록. */
	private List<Relation> relations;

	/** namespace 블록 목록. */
	private List<NamespaceBlock> namespaces;

	/** 색 관련 문장 목록. */
	private List<StyleRule> styles;

	/** 주석 목록 (약속 문서 6절). */
	private List<Comment> comments;

	/** 미지원 기능 목록 (약속 문서 7절). */
	private List<Unsupported> unsupported;

	public ClassModel(String direction, List<ClassNode> classes, List<Relation> relations, List<NamespaceBlock> namespaces, List<StyleRule> styles, List<Comment> comments, List<Unsupported> unsupported) {
		this.direction = direction;
		this.classes = classes == null ? new ArrayList<ClassNode>() : new ArrayList<ClassNode>(classes);
		this.relations = relations == null ? new ArrayList<Relation>() : new ArrayList<Relation>(relations);
		this.namespaces = namespaces == null ? new ArrayList<NamespaceBlock>() : new ArrayList<NamespaceBlock>(namespaces);
		this.styles = styles == null ? new ArrayList<StyleRule>() : new ArrayList<StyleRule>(styles);
		this.comments = comments == null ? new ArrayList<Comment>() : new ArrayList<Comment>(comments);
		this.unsupported = unsupported == null ? new ArrayList<Unsupported>() : new ArrayList<Unsupported>(unsupported);
	}

	public String getDirection() {
		return direction;
	}

	public List<ClassNode> getClasses() {
		if (classes == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(classes);
	}

	public List<Relation> getRelations() {
		if (relations == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(relations);
	}

	public List<NamespaceBlock> getNamespaces() {
		if (namespaces == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(namespaces);
	}

	public List<StyleRule> getStyles() {
		if (styles == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(styles);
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
		if (!(obj instanceof ClassModel)) {
			return false;
		}
		ClassModel other = (ClassModel) obj;
		return Objects.equals(direction, other.direction)
				&& getClasses().equals(other.getClasses())
				&& getRelations().equals(other.getRelations())
				&& getNamespaces().equals(other.getNamespaces())
				&& getStyles().equals(other.getStyles())
				&& getComments().equals(other.getComments())
				&& getUnsupported().equals(other.getUnsupported());
	}

	@Override
	public int hashCode() {
		return Objects.hash(direction, getClasses(), getRelations(), getNamespaces(), getStyles(), getComments(), getUnsupported());
	}

	@Override
	public String toString() {
		return "ClassModel{direction=" + direction
				+ ", classes=" + getClasses()
				+ ", relations=" + getRelations()
				+ ", namespaces=" + getNamespaces()
				+ ", styles=" + getStyles()
				+ ", comments=" + getComments()
				+ ", unsupported=" + getUnsupported()
				+ "}";
	}
}
