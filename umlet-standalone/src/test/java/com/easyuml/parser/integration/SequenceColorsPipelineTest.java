package com.easyuml.parser.integration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.parser.NodeMermaidParser;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.sequence.SequenceDiagramConverter;
import com.easyuml.sequence.SequenceLayout;
import com.easyuml.sync.LayoutComments;
import com.easyuml.sync.SequenceStyles;

/**
 * `%% @style` 줄이 진짜 파서를 거쳐 시퀀스 요소의 색이 되는지, 그림(요소 수·위치)은 그대로인지 확인한다.
 * 번호는 모델 statements의 0부터 센 위치다.
 */
public class SequenceColorsPipelineTest {

	private static final String CODE = "sequenceDiagram\n  participant A as 앱\n  participant S as 서버\n  A->>+S: 요청\n"
			+ "  alt 성공\n    S-->>A: 응답\n  else 실패\n    S-->>A: 오류\n  end\n  deactivate S\n  Note right of S: 메모\n";

	private static NodeMermaidParser parser;

	@BeforeClass
	public static void setUp() {
		Assume.assumeTrue("진짜 파서를 쓸 수 없어 건너뛴다(node가 없거나 mermaid-bridge에서 npm ci, npm run build:grammar를 하지 않았다)",
				PipelineSupport.nodeReady());
		parser = NodeMermaidParser.fromRepository();
	}

	@AfterClass
	public static void tearDown() {
		if (parser != null) {
			parser.close();
		}
	}

	private static SequenceModel model(String text) {
		ParseResult parsed = parser.parse(text);
		assertTrue(parsed.getErrors().toString(), parsed.isOk());
		assertEquals("sequence", parsed.getKind());
		return parsed.getSequenceModel();
	}

	/** 앱과 같은 순서: 주석에서 위치·색을 읽어 변환기에 넘긴다. */
	private static SequenceLayout draw(String text) {
		SequenceModel model = model(text);
		return SequenceDiagramConverter.convert(model, LayoutComments.readComments(model.getComments()), null, null,
				SequenceStyles.byKey(SequenceStyles.read(model.getComments())), null, PipelineSupport.MEASURER);
	}

	private static String panel(SequenceLayout layout, String key) {
		ElementSpec spec = layout.find(key);
		assertNotNull("요소가 없다: " + key + " " + PipelineSupport.keys(layout), spec);
		return spec.getPanelAttributes();
	}

	@Test
	public void numbersAreStatementPositionsAcrossAllKinds() {
		SequenceModel model = model(CODE);
		List<String> types = new ArrayList<String>();
		for (int i = 0; i < model.getStatements().size(); i++) {
			types.add(i + ":" + model.getStatements().get(i).getType());
		}
		assertEquals("[0:message, 1:activate, 2:blockStart, 3:message, 4:blockDivider, 5:message, 6:blockEnd, 7:deactivate, 8:note]", types.toString());
		List<String> keys = PipelineSupport.keys(draw(CODE));
		assertEquals("[participant:A, participant:S, lifeline:A, lifeline:S, message:0, activation:1, frame:2, message:3, divider:4, message:5, note:8]", keys.toString());
	}

	@Test
	public void skippedBlocksUseUpNumbersAndAutonumberDoesNot() {
		String text = "sequenceDiagram\n  autonumber\n  participant A\n  participant B\n  rect rgb(200,200,200)\n  A->>B: x\n  end\n  A->>B: y\n  Note over A,B: n\n";
		List<String> keys = PipelineSupport.keys(draw(text));
		assertTrue(keys.toString(), keys.contains("message:1") && keys.contains("message:3") && keys.contains("note:4"));
		assertFalse("autonumber는 문장이 아니라 번호를 쓰지 않는다: " + keys, keys.contains("note:5"));
	}

	/** 테스트 7: @style 줄이 어디에 있어도 오류가 없고 요소 수·위치·모양이 같다. 패널 글만 색 줄이 다르다. */
	@Test
	public void styleLinesAnywhereDoNotChangeTheDrawingExceptColors() {
		String[] lines = CODE.split("\n", -1);
		StringBuilder spread = new StringBuilder("%% @style S fill:#f3dfaf,stroke:#333333\n");
		for (int i = 0; i < lines.length - 1; i++) {
			spread.append(lines[i]).append('\n');
			String[] indents = { "", "  ", "\t", "      " };
			spread.append(indents[i % indents.length]).append("%% @style note:8 fill:yellow\n");
		}
		spread.append("%% @style frame:2 stroke:red");
		String styled = spread.toString();

		SequenceLayout plain = draw(CODE);
		SequenceLayout colored = draw(styled);
		assertEquals(PipelineSupport.keys(plain), PipelineSupport.keys(colored));
		for (ElementSpec spec : plain.specs) {
			ElementSpec other = colored.find(spec.getKey());
			assertEquals(spec.getKey() + " bounds", spec.getBounds().toString(), other.getBounds().toString());
			assertEquals(spec.getKey() + " 종류", spec.getId(), other.getId());
			assertEquals(spec.getKey() + " 점", spec.getAdditionalAttributes(), other.getAdditionalAttributes());
		}
		assertEquals(plain.skipped.size(), colored.skipped.size());
		assertTrue(panel(colored, "participant:S"), panel(colored, "participant:S").contains("bg=#f3dfaf"));
		assertTrue(panel(colored, "note:8"), panel(colored, "note:8").contains("bg=yellow"));
		assertTrue(panel(colored, "frame:2"), panel(colored, "frame:2").contains("fg=red"));
	}

	/** 색 줄은 요소 종류마다 자기 자리에 들어간다: 있던 줄은 그 자리에서 바꾸고, 없으면 group 줄 앞 또는 맨 끝에 더한다. */
	@Test
	public void colorLinesLandInPanelTextOfEachElementKind() {
		String styled = CODE.replace("sequenceDiagram\n", "sequenceDiagram\n"
				+ "%% @style S fill:#f3dfaf,stroke:#333333\n"
				+ "%% @style lifeline:S fill:red\n"
				+ "%% @style activation:1 fill:blue,stroke:green\n"
				+ "%% @style frame:2 fill:#ccffcc\n"
				+ "%% @style message:0 stroke:blue,fill:red\n"
				+ "%% @style divider:4 stroke:orange\n"
				+ "%% @style note:8 fill:yellow,stroke:#336699\n");
		SequenceLayout layout = draw(styled);
		assertEquals("서버\nbg=#f3dfaf\nfg=#333333\ngroup=seq-S", panel(layout, "participant:S"));
		assertEquals("몸통은 있던 bg 줄을 그 자리에서 바꾼다", "bg=red\ngroup=seq-S", panel(layout, "lifeline:S"));
		assertEquals("활성 막대: bg 줄 자리에서 바꾸고 fg는 group 앞", "bg=blue\nlayer=1\nfg=green\ngroup=seq-S", panel(layout, "activation:1"));
		assertEquals("alt [성공]\nlayer=-1\nbg=#ccffcc", panel(layout, "frame:2"));
		assertEquals("메시지는 선(stroke)만. fill은 무시", "lt=->>>\n요청\nfg=blue", panel(layout, "message:0"));
		assertEquals("lt=.\n[실패]\nfg=orange", panel(layout, "divider:4"));
		assertEquals("메모\nbg=yellow\nlayer=1\nfg=#336699", panel(layout, "note:8"));
		assertEquals("색 줄이 없는 요소는 그대로", panel(draw(CODE), "participant:A"), panel(layout, "participant:A"));
		assertEquals("lt=.>>>\n응답", panel(layout, "message:3"));
	}

	@Test
	public void unknownTargetsAndNumbersOutOfRangeAreIgnored() {
		String styled = CODE.replace("sequenceDiagram\n", "sequenceDiagram\n%% @style 없는참여자 fill:red\n%% @style note:99 fill:red\n%% @style message:7 stroke:red\n"
				+ "%% @style A B fill:red\n%% @style class:A fill:red\n");
		SequenceLayout plain = draw(CODE);
		SequenceLayout layout = draw(styled);
		assertEquals(PipelineSupport.keys(plain), PipelineSupport.keys(layout));
		for (ElementSpec spec : plain.specs) {
			assertEquals(spec.getKey(), spec.getPanelAttributes(), layout.find(spec.getKey()).getPanelAttributes());
		}
	}

	@Test
	public void participantGroupLineStaysLastWithColors() {
		Map<String, Map<String, String>> colors = SequenceStyles.readSource(CODE.replace("sequenceDiagram\n",
				"sequenceDiagram\n%% @style S fill:red,stroke:blue\n%% @style lifeline:S stroke:blue\n%% @style activation:1 fill:red\n"));
		SequenceModel model = model(CODE);
		SequenceLayout layout = SequenceDiagramConverter.convert(model, null, null, null, SequenceStyles.byKey(colors), null, PipelineSupport.MEASURER);
		for (String key : new String[] { "participant:S", "lifeline:S", "activation:1" }) {
			String[] lines = panel(layout, key).split("\n");
			assertEquals(key, "group=seq-S", lines[lines.length - 1]);
		}
	}
}
