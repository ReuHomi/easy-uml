package com.easyuml.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import com.baselet.control.basics.geom.Point;
import com.easyuml.classdiagram.RelationRoute;
import com.easyuml.classdiagram.RelationRoute.Anchor;
import com.easyuml.classdiagram.RelationRoute.Side;

/** #106 B10: 선언과 문장이 한 줄에 있어도(`sequenceDiagram;participant S`) 그 줄을 선언 줄로 보고 주석을 그 다음 줄에 넣는다. */
public class DiagramDeclarationTest {

	private static int find(String source, boolean sequenceOnly) {
		return DiagramDeclaration.find(Arrays.asList(source.split("\n", -1)), sequenceOnly);
	}

	@Test
	public void theFirstContentLineIsTheDeclarationWhenItStartsWithTheKeyword() {
		assertEquals(0, find("sequenceDiagram", true));
		assertEquals(0, find("sequenceDiagram;participant S", true));
		assertEquals(0, find("  sequenceDiagram ;  participant S", true));
		assertEquals(0, find("sequenceDiagram participant S", true));
		assertEquals(0, find("sequenceDiagram;", true));
		assertEquals(0, find("sequenceDiagram%% 주석", true));
		assertEquals("빈 줄과 %% 줄은 건너뛴다", 3, find("\n%% @layout S 20 20\n  \nsequenceDiagram;participant S", true));
		assertEquals(0, find("classDiagram", false));
		assertEquals(0, find("classDiagram-v2", false));
		assertEquals(0, find("classDiagram  ", false));
		assertEquals("시퀀스만 찾으면 클래스 선언은 아니다", -1, find("classDiagram", true));
	}

	@Test
	public void otherTextIsNotADeclaration() {
		assertEquals(-1, find("sequenceDiagramX", true));
		assertEquals(-1, find("sequenceDiagram-x", true));
		assertEquals(-1, find("sequenceDiagram_2", true));
		assertEquals(-1, find("classDiagram2", false));
		assertEquals(-1, find("classDiagram-v3", false));
		assertEquals("첫 내용 줄이 선언이 아니면 뒤 줄은 보지 않는다", -1, find("participant S\nsequenceDiagram", true));
		assertEquals("다른 줄 안의 글자는 선언이 아니다", 0, find("sequenceDiagram\nnote over S: sequenceDiagram", true));
		assertEquals(-1, find("%% sequenceDiagram", true));
		assertEquals(-1, find("", false));
	}

	/** 맨 앞의 머리말(`---` … `---`)은 브리지(prep.mjs)처럼 건너뛴다. 머리말이 있어도 주석은 선언 줄 다음에 들어간다. */
	@Test
	public void frontMatterBeforeTheDeclarationIsSkipped() {
		String sequence = "---\ntitle: Demo\n---\nsequenceDiagram\nparticipant S";
		String klass = "---\ntitle: Demo\n---\nclassDiagram\nclass A";
		assertEquals(3, find(sequence, true));
		assertEquals(3, find(klass, false));
		assertEquals("닫는 줄 뒤에 공백·탭이 있어도 된다", 4, find("---\ntitle: Demo\n--- \t\n\nsequenceDiagram;participant S", true));
		assertEquals("닫는 줄이 없으면 머리말이 아니다", -1, find("---\ntitle: Demo\nsequenceDiagram", true));
		assertEquals("머리말은 맨 앞에서만 인정한다", -1, find("\n---\ntitle: Demo\n---\nsequenceDiagram", true));
		assertEquals("---\ntitle: Demo\n---\nsequenceDiagram\n%% @layout S 140 80\nparticipant S",
				CanvasMoves.writeAll(sequence, Collections.singletonMap("S", new Point(140, 80))));
		assertEquals("---\ntitle: Demo\n---\nclassDiagram\n%% @layout A 20 30\nclass A",
				CanvasMoves.writeAll(klass, Collections.singletonMap("A", new Point(20, 30))));
	}

	/** 이슈의 재현: 색·위치·크기·글자 크기 주석을 선언 줄 다음에 넣고 선언 줄은 그대로 둔다. */
	@Test
	public void writersPutTheFirstCommentAfterAnInlineDeclaration() {
		String source = "sequenceDiagram;participant S";
		Map<String, Map<String, String>> red = Collections.singletonMap("S", Collections.singletonMap(SequenceStyles.BG, "RED"));
		assertEquals(source + "\n%% @style S fill:red", SequenceStyles.write(source, red).getSource());
		assertEquals(source + "\n%% @layout S 140 80", CanvasMoves.writeAll(source, Collections.singletonMap("S", new Point(140, 80))));
		assertEquals(source + "\n%% @size S 200 60", BoxComments.writeSize(source, "S", 200, 60));
		assertEquals(source + "\n%% @font S 20", BoxComments.writeFont(source, "S", 20));

		String twoLines = "sequenceDiagram;participant A\nparticipant B\n";
		assertEquals("sequenceDiagram;participant A\n%% @layout B 30 40\nparticipant B\n", LayoutComments.write(twoLines, "B", new Point(30, 40)));
	}

	/** 클래스 문법은 선언 줄 뒤에 문장을 받지 않는다. 경로 주석은 지금처럼 앞 주석 줄을 건너뛴 선언 줄 다음에 들어간다. */
	@Test
	public void aRouteStillGoesAfterTheClassDeclaration() {
		String source = "%% 그림 설명\n\nclassDiagram  \nclass A\nclass B\nA --> B\n";
		RelationRoute route = new RelationRoute(new Anchor(Side.BOTTOM, 40), Collections.singletonList(new Point(200, 200)), new Anchor(Side.TOP, 40));
		String written = RouteComments.write(source, "A B none arrow solid 1", route);
		assertTrue(written, written.startsWith("%% 그림 설명\n\nclassDiagram  \n%% @route A B none arrow solid 1 "));
	}

	@Test
	public void laterCommentsStillGoAfterTheLastCommentOfTheirKind() {
		String source = "sequenceDiagram;participant S;participant T\n%% @layout S 20 20\n";
		Map<String, Point> moves = new LinkedHashMap<String, Point>();
		moves.put("T", new Point(200, 20));
		assertEquals("sequenceDiagram;participant S;participant T\n%% @layout S 20 20\n%% @layout T 200 20\n", CanvasMoves.writeAll(source, moves));
	}
}
