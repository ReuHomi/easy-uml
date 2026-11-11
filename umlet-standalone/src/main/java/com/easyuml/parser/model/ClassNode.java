package com.easyuml.parser.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 클래스 하나. 약속 문서 4절.
 *
 * <p>필드 이름은 약속 문서 JSON의 칸 이름과 같다. Gson이 이름으로 채운다.</p>
 *
 * Contract: docs/contracts/model-json.md
 */
public final class ClassNode {

	/** 클래스 이름. 코드 안에서 유일하다. */
	private String name;

	/** 화면에 보일 이름. 별도 라벨이 없으면 name과 같다. */
	private String label;

	/** 제네릭 글. 없으면 null. */
	private String generic;

	/** 꺾쇠를 뺀 annotation 목록. */
	private List<String> annotations;

	/** 속한 namespace 이름. 없으면 null. */
	private String namespace;

	/** {@code class X} 문장으로 선언했으면 true. */
	private boolean declared;

	/** 원문 위치들. */
	private ClassRange range;

	/** 멤버 목록. 원문 순서. */
	private List<Member> members;

	public ClassNode(String name, String label, String generic, List<String> annotations, String namespace, boolean declared, ClassRange range, List<Member> members) {
		this.name = name;
		this.label = label;
		this.generic = generic;
		this.annotations = annotations == null ? new ArrayList<String>() : new ArrayList<String>(annotations);
		this.namespace = namespace;
		this.declared = declared;
		this.range = range;
		this.members = members == null ? new ArrayList<Member>() : new ArrayList<Member>(members);
	}

	public String getName() {
		return name;
	}

	public String getLabel() {
		return label;
	}

	public String getGeneric() {
		return generic;
	}

	public List<String> getAnnotations() {
		if (annotations == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(annotations);
	}

	public String getNamespace() {
		return namespace;
	}

	public boolean isDeclared() {
		return declared;
	}

	public ClassRange getRange() {
		return range;
	}

	public List<Member> getMembers() {
		if (members == null) {
			return Collections.emptyList();
		}
		return Collections.unmodifiableList(members);
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj) {
			return true;
		}
		if (!(obj instanceof ClassNode)) {
			return false;
		}
		ClassNode other = (ClassNode) obj;
		return Objects.equals(name, other.name)
				&& Objects.equals(label, other.label)
				&& Objects.equals(generic, other.generic)
				&& getAnnotations().equals(other.getAnnotations())
				&& Objects.equals(namespace, other.namespace)
				&& declared == other.declared
				&& Objects.equals(range, other.range)
				&& getMembers().equals(other.getMembers());
	}

	@Override
	public int hashCode() {
		return Objects.hash(name, label, generic, getAnnotations(), namespace, declared, range, getMembers());
	}

	@Override
	public String toString() {
		return "ClassNode{name=" + name
				+ ", label=" + label
				+ ", generic=" + generic
				+ ", annotations=" + getAnnotations()
				+ ", namespace=" + namespace
				+ ", declared=" + declared
				+ ", range=" + range
				+ ", members=" + getMembers()
				+ "}";
	}
}
