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
import com.easyuml.classdiagram.ScaledTextMeasurer;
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
	 *           몸통 아래 끝 == max(마지막 커서 + 20, 가장 낮은 활성 막대 아래 끝 + 10). 활성 막대가 없으면 마지막 커서 + 20.
	 *           모든 bounds는 확대 100% 기준 절대 px. fixed와 previous의 점이 모두 10의 배수이면, 모든 bounds는 10의 배수.
	 *           message의 첫 점은 from 몸통 변, 마지막 점은 to 몸통 변 위.
	 *           fixed에 있는 이름은 머리 상자 bounds.x, y가 fixed 값과 같음.
	 *           fixed에 없고 previous에 "participant:<name>"이 있으면 머리 상자 bounds.x, y가 그 값과 같음.
	 *           result.skipped == 그리지 않은 문장의 (type, range), 문장 순서.
	 * Effects:  measurer로 글 너비와 줄 높이를 읽는다.
	 * Contract: docs/contracts/model-json.md
	 */
	public static SequenceLayout convert(SequenceModel model, Map<String, Point> fixed, SequenceLayout previous, TextMeasurer measurer) {
		return convert(model, fixed, null, null, previous, measurer);
	}

	/**
	 * Purpose:  convert에 손으로 정한 머리 상자 크기(`%% @size`)와 글자 크기(`%% @font`)를 더한다.
	 * Requires: convert(model, fixed, previous, measurer)의 Requires
	 *           && sizes: 참여자 이름 → {너비, 높이}(확대 100% 기준 px, 1 이상). 없으면 null 또는 빈 맵
	 *           && fonts: 참여자 이름 → UMLet 글자 크기(1 이상). 없으면 null 또는 빈 맵
	 * Ensures:  sizes와 fonts가 비면 result == convert(model, fixed, previous, measurer)
	 *           && fonts[n]이 있으면 머리 상자 n의 패널 글 == PanelText.withParticipantGroup(headerText + "\nfontsize=" + fonts[n], n)
	 *              이고 필요 크기는 ScaledTextMeasurer.of(measurer, fonts[n])로 잰 headerSize
	 *           && sizes[n]이 있으면 머리 상자 n의 너비 == max(올림20(sizes[n][0]), 필요 너비),
	 *              높이 후보 == max(올림10(sizes[n][1]), 필요 높이). 모든 머리 상자 높이 == 후보의 최댓값(SequenceLayouter.place)
	 *           && 그 밖은 convert(model, fixed, previous, measurer)의 Ensures와 같다
	 * Effects:  measurer로 글 너비와 줄 높이를 읽는다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static SequenceLayout convert(SequenceModel model, Map<String, Point> fixed, Map<String, int[]> sizes, Map<String, Integer> fonts,
			SequenceLayout previous, TextMeasurer measurer) {
		return convert(model, fixed, sizes, fonts, null, previous, measurer);
	}

	/**
	 * Purpose:  convert에 `%% @style` 줄이 정한 요소 색을 더한다. 색은 크기·위치를 바꾸지 않는다.
	 * Requires: convert(model, fixed, sizes, fonts, previous, measurer)의 Requires
	 *           && colors: 요소 key({@code participant:S}, {@code note:6} 등) → {"bg" 또는 "fg" → UMLet 색 값}. 없으면 null 또는 빈 맵
	 * Ensures:  colors가 비면 result == convert(model, fixed, sizes, fonts, previous, measurer)
	 *           && colors[key][k]가 있으면 그 key 요소의 패널 글에 "k=값" 줄이 한 번만 있다. 같은 키 줄이 있었으면 그 자리의 줄을 바꾸고,
	 *              없었으면 마지막 줄이 "group=seq-"로 시작할 때 그 앞에, 아니면 맨 끝에 더한다
	 *           && 모든 요소의 key·종류·bounds·추가 속성과 요소 순서는 colors가 없을 때와 같다
	 *           && 없는 key의 색은 무시한다
	 * Effects:  measurer로 글 너비와 줄 높이를 읽는다.
	 * Contract: docs/contracts/layout-comment.md
	 */
	public static SequenceLayout convert(SequenceModel model, Map<String, Point> fixed, Map<String, int[]> sizes, Map<String, Integer> fonts,
			Map<String, Map<String, String>> colors, SequenceLayout previous, TextMeasurer measurer) {
		Map<String, Point> safeFixed = fixed == null ? Collections.<String, Point> emptyMap() : fixed;
		Map<String, int[]> manualSizes = sizes == null ? Collections.<String, int[]> emptyMap() : sizes;
		Map<String, Integer> manualFonts = fonts == null ? Collections.<String, Integer> emptyMap() : fonts;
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
			Integer font = manualFonts.get(p.getName());
			int[] size = ParticipantTextBuilder.headerSize(lines, ScaledTextMeasurer.of(measurer, font));
			int[] manual = manualSizes.get(p.getName());
			if (manual != null) {
				size = new int[] { Math.max(Grid.up(manual[0], 20), size[0]), Math.max(Grid.up10(manual[1]), size[1]) };
			}
			names.add(p.getName());
			headerTexts.add(ParticipantTextBuilder.headerText(p) + (font == null ? "" : "\nfontsize=" + font));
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
		return new SequenceLayout(PanelText.withColors(specs, colors), drawing.skipped);
	}

	static String participantKey(String name) {
		return "participant:" + name;
	}
}
