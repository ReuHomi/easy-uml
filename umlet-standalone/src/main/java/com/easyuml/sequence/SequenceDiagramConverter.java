package com.easyuml.sequence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baselet.control.basics.geom.Point;
import com.baselet.control.basics.geom.Rectangle;
import com.baselet.control.enums.ElementId;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.TextMeasurer;
import com.easyuml.parser.model.Participant;
import com.easyuml.parser.model.SeqStatement;
import com.easyuml.parser.model.SequenceModel;

/**
 * 시퀀스 모델 → UMLet 요소 명세. 설계: docs/sequence/design.md
 */
public final class SequenceDiagramConverter {

	static final String BODY_PANEL = "bg=#e0e0e0";

	private SequenceDiagramConverter() {}

	/**
	 * Requires: model != null (ok·kind는 parser의 ParseResult가 확인)
	 *           message의 from·to는 model.participants의 name 안에 있음
	 *           fixed의 점은 머리 상자 왼쪽 위, 정수 (확대 100% 기준 절대 px). fixed, previous는 null 가능
	 *           measurer != null
	 * Ensures:  result.specs에 participants마다 key "participant:<name>", "lifeline:<name>" UMLGeneric 두 개,
	 *           message마다 key "message:<i>" Relation,
	 *           참여자를 찾은 activate마다 key {@code activation:<i>} UMLGeneric,
	 *           rect가 아닌 blockStart마다 key {@code frame:<i>} UMLFrame,
	 *           짝이 있는 rect 아닌 blockDivider마다 key {@code divider:<i>} Relation,
	 *           배치 위치와 참여자를 찾은 note마다 key {@code note:<i>} UMLNote 하나. i는 문장 목록의 0부터 센 위치.
	 *           name에 공백이 없으면 그 참여자의 머리 상자·몸통·활성 막대의 패널 글 마지막 줄 == "group=seq-" + name.
	 *           name에 공백이 있는 참여자 및 메시지·틀·구분선·note에는 그룹 설정 줄을 더하지 않음.
	 *           머리 상자, 몸통, 문장 요소 순으로 넣고, 문장 요소는 i 순서다.
	 *           세로 커서는 모든 머리 상자 아래 끝의 최댓값 + 20에서 시작해 설계 7절 규칙으로 진행한다.
	 *           몸통 아래 끝 == 마지막 커서 + 20.
	 *           모든 bounds는 확대 100% 기준 절대 px. fixed와 previous의 점이 모두 10의 배수이면, 모든 bounds는 10의 배수.
	 *           message의 첫 점은 from 몸통 변, 마지막 점은 to 몸통 변 위.
	 *           fixed에 있는 이름은 머리 상자 bounds.x, y가 fixed 값과 같음.
	 *           fixed에 없고 previous에 "participant:<name>"이 있으면 머리 상자 bounds.x, y가 그 값과 같음.
	 *           result.skipped == 그리지 않은 문장의 (type, range), 문장 순서.
	 * Effects:  measurer로 글 너비와 줄 높이를 읽는다.
	 * Contract: docs/contracts/model-json.md
	 */
	public static SequenceLayout convert(SequenceModel model, Map<String, Point> fixed, SequenceLayout previous, TextMeasurer measurer) {
		Map<String, Point> safeFixed = fixed == null ? Collections.<String, Point> emptyMap() : fixed;
		List<Participant> participants = model.getParticipants();
		List<SeqStatement> statements = model.getStatements();

		List<String> names = new ArrayList<String>();
		List<String> headerTexts = new ArrayList<String>();
		int n = participants.size();
		int[] widths = new int[n];
		int[] heights = new int[n];
		Map<String, Point> decided = new HashMap<String, Point>();
		for (int k = 0; k < n; k++) {
			Participant p = participants.get(k);
			List<String> lines = ParticipantTextBuilder.headerLines(p);
			int[] size = ParticipantTextBuilder.headerSize(lines, measurer);
			names.add(p.getName());
			headerTexts.add(ParticipantTextBuilder.headerText(p));
			widths[k] = size[0];
			heights[k] = size[1];

			Point pos = safeFixed.get(p.getName());
			if (pos == null && previous != null) {
				ElementSpec old = previous.find(participantKey(p.getName()));
				if (old != null) {
					pos = new Point(old.getBounds().getX(), old.getBounds().getY());
				}
			}
			if (pos != null) {
				decided.put(p.getName(), pos);
			}
		}

		Set<String> knownNames = new HashSet<String>(names);
		SequenceNote[] notes = new SequenceNote[statements.size()];
		for (int i = 0; i < statements.size(); i++) {
			SeqStatement s = statements.get(i);
			if ("note".equals(s.getType())) {
				notes[i] = SequenceNote.measure(s, knownNames, measurer);
			}
		}
		Map<String, Rectangle> headers = SequenceLayouter.place(names, widths, heights, statements, notes, decided, measurer);
		StatementLayout drawing = StatementLayout.draw(statements, notes, headers, measurer);

		List<ElementSpec> specs = new ArrayList<ElementSpec>();
		for (int k = 0; k < n; k++) {
			String name = names.get(k);
			String panel = PanelText.withParticipantGroup(headerTexts.get(k), name);
			specs.add(new ElementSpec(participantKey(name), ElementId.UMLGeneric, headers.get(name), panel, ""));
		}
		for (String name : names) {
			String panel = PanelText.withParticipantGroup(BODY_PANEL, name);
			specs.add(new ElementSpec("lifeline:" + name, ElementId.UMLGeneric, drawing.bodies.get(name), panel, ""));
		}
		for (ElementSpec element : drawing.elements) {
			if (element != null) {
				specs.add(element);
			}
		}
		return new SequenceLayout(specs, drawing.skipped);
	}

	static String participantKey(String name) {
		return "participant:" + name;
	}
}
