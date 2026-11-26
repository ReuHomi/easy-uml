package com.easyuml.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.Comment;
import com.easyuml.parser.model.Member;
import com.easyuml.parser.model.NamespaceBlock;
import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.Participant;
import com.easyuml.parser.model.Relation;
import com.easyuml.parser.model.SeqStatement;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.parser.model.SourcePos;
import com.easyuml.parser.model.SourceRange;
import com.easyuml.parser.model.StyleRule;
import com.easyuml.parser.model.Unsupported;

public class ModelJsonTest {

	private static Map<String, String[]> examples;

	@BeforeClass
	public static void loadExamples() {
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
	}

	private static ParseResult parsed(String name) {
		String[] pair = examples.get(name);
		assertNotNull("예시 없음: " + name, pair);
		return ModelJson.parse(pair[1]);
	}

	private static String mmd(String name) {
		return examples.get(name)[0];
	}

	@Test
	public void everyExampleHasAtLeastNinePairs() {
		assertTrue("예시 수: " + examples.size(), examples.size() >= 9);
	}

	@Test
	public void everyExampleParsesWithoutException() {
		for (Map.Entry<String, String[]> entry : examples.entrySet()) {
			ParseResult result = ModelJson.parse(entry.getValue()[1]);
			assertNotNull(entry.getKey(), result);
			assertEquals(entry.getKey(), 1, result.getSchema());
			assertEquals(entry.getKey(), !entry.getKey().contains("error"), result.isOk());
		}
	}

	@Test
	public void everyRangeMatchesLineColAndTrimmedText() {
		for (Map.Entry<String, String[]> entry : examples.entrySet()) {
			String source = entry.getValue()[0];
			for (SourceRange range : collectRanges(ModelJson.parse(entry.getValue()[1]))) {
				String where = entry.getKey() + " " + range;
				assertOffsetMatchesLineCol(where, source, range.getStart());
				assertOffsetMatchesLineCol(where, source, range.getEnd());
				String text = range.textOf(source);
				assertFalse(where + " 빈 글", text.isEmpty());
				assertFalse(where + " 앞 공백", Character.isWhitespace(text.charAt(0)));
				assertFalse(where + " 뒤 공백", Character.isWhitespace(text.charAt(text.length() - 1)));
			}
		}
	}

	@Test
	public void classBasicValues() {
		ParseResult result = parsed("01-class-basic");
		assertTrue(result.isOk());
		assertEquals("class", result.getKind());
		assertNull(result.getSequenceModel());
		ClassModel model = result.getClassModel();
		assertEquals(Arrays.asList("Animal", "Dog"), classNames(model));

		List<Member> members = model.getClasses().get(0).getMembers();
		assertEquals(3, members.size());
		Member eat = members.get(2);
		assertEquals("method", eat.getKind());
		assertEquals("+", eat.getVisibility());
		assertEquals("+eat(food) void", eat.getText());
		assertRange(eat.getRange(), 6, 4, 91, 6, 19, 106);

		assertEquals(1, model.getRelations().size());
		Relation relation = model.getRelations().get(0);
		assertEquals("Animal", relation.getFrom());
		assertEquals("Dog", relation.getTo());
		assertEquals("extension", relation.getFromEnd());
		assertEquals("none", relation.getToEnd());
		assertEquals("solid", relation.getLine());
		assertNull(relation.getLabel());
		assertRange(relation.getRange(), 9, 2, 125, 9, 17, 140);

		assertEquals(1, model.getComments().size());
		assertEquals("%% @layout Animal 120 80", model.getComments().get(0).getText());
	}

	@Test
	public void classDuplicateRelationsAreDistinct() {
		List<Relation> relations = parsed("03-class-duplicate").getClassModel().getRelations();
		assertEquals(2, relations.size());
		assertNotEquals(relations.get(0).getRange(), relations.get(1).getRange());
		assertEquals(0, relations.get(0).getIndex());
		assertEquals(1, relations.get(1).getIndex());
	}

	@Test
	public void classNamespaceValues() {
		ClassModel model = parsed("05-class-namespace").getClassModel();
		List<String> namespaceNames = new ArrayList<String>();
		for (NamespaceBlock block : model.getNamespaces()) {
			namespaceNames.add(block.getName());
		}
		assertEquals(Arrays.asList("Zoo"), namespaceNames);
		ClassNode animal = classNamed(model, "Animal");
		assertEquals("Zoo", animal.getNamespace());
		assertEquals("Zoo", classNamed(model, "Keeper").getNamespace());
		assertNotNull(animal.getRange().getStatement());
	}

	@Test
	public void sequenceBlockStatementOrder() {
		ParseResult result = parsed("07-seq-blocks");
		assertEquals("sequence", result.getKind());
		assertNull(result.getClassModel());
		List<String> types = new ArrayList<String>();
		for (SeqStatement statement : result.getSequenceModel().getStatements()) {
			types.add(statement.getType());
		}
		assertEquals(Arrays.asList("blockStart", "message", "blockEnd", "blockStart", "message", "activate", "message", "deactivate",
				"blockDivider", "message", "blockEnd", "blockStart", "message", "blockEnd", "note", "note"), types);
	}

	@Test
	public void classSyntaxErrorValues() {
		ParseResult result = parsed("08-error-class");
		assertFalse(result.isOk());
		assertNull(result.getKind());
		assertNull(result.getClassModel());
		assertNull(result.getSequenceModel());
		assertEquals(1, result.getErrors().size());
		ParseError error = result.getErrors().get(0);
		assertEquals("MINUS", error.getFound());
		assertEquals(Arrays.asList("LINE", "DOTTED_LINE"), error.getExpected());
		assertRange(error.getRange(), 5, 9, 60, 5, 11, 62);
	}

	@Test
	public void unknownDiagramErrorHasNoRange() {
		ParseResult result = parsed("09-error-unknown");
		assertFalse(result.isOk());
		assertNull(result.getErrors().get(0).getRange());
	}

	@Test
	public void lollipopValuesIfExamplePresent() {
		Assume.assumeTrue(examples.containsKey("10-class-lollipop"));
		ClassModel model = parsed("10-class-lollipop").getClassModel();
		assertEquals(Arrays.asList("Car"), classNames(model));
		Relation first = model.getRelations().get(0);
		assertEquals("Drivable", first.getFrom());
		assertEquals("lollipop", first.getFromEnd());
		Relation second = model.getRelations().get(1);
		assertEquals("Serializable", second.getTo());
		assertEquals("lollipop", second.getToEnd());
	}

	@Test
	public void classExtrasStyleKindsAndNames() {
		List<StyleRule> styles = parsed("04-class-extras").getClassModel().getStyles();
		assertEquals(Arrays.asList("style", "classDef", "cssClass"), styleKinds(styles));
		assertEquals(Arrays.asList(null, null, "warm"), styleNames(styles));
	}

	@Test
	public void inlineStyleValues() {
		ClassModel model = parsed("11-class-inline-style").getClassModel();
		assertEquals(Arrays.asList("Dog", "Cat"), classNames(model));
		assertEquals(1, classNamed(model, "Cat").getMembers().size());

		List<StyleRule> styles = model.getStyles();
		assertEquals(Arrays.asList("cssClass", "cssClass", "classDef", "cssClass", "classDef"), styleKinds(styles));
		assertEquals(Arrays.asList("warm", "cool", null, "cool", null), styleNames(styles));

		assertEquals(Arrays.asList("Dog"), styles.get(0).getTargets());
		assertEquals(":::warm", styles.get(0).getText());
		assertRange(styles.get(0).getRange(), 2, 11, 24, 2, 18, 31);
		assertEquals(Arrays.asList("Cat"), styles.get(1).getTargets());
		assertEquals(":::cool", styles.get(1).getText());
		assertRange(styles.get(1).getRange(), 3, 11, 43, 3, 18, 50);

		for (int i = 1; i < styles.size(); i++) {
			assertTrue("styles[" + i + "] 시작 위치가 앞 항목보다 커야 한다",
					styles.get(i).getRange().getStart().getOffset() > styles.get(i - 1).getRange().getStart().getOffset());
		}
	}

	@Test
	public void validatesTopLevelSuccessFieldsAndAcceptsUnknownField() {
		assertFormatFailure("{\"schema\":1,\"ok\":true,\"kind\":\"class\"}", "classes");
		assertFormatFailure("{\"schema\":1,\"ok\":true,\"kind\":\"sequence\",\"participants\":[],\"comments\":[],\"unsupported\":[]}", "statements");
		assertFormatFailure("{\"schema\":1,\"ok\":true,\"kind\":\"other\"}", "kind");
		String json = examples.get("01-class-basic")[1];
		String withUnknown = json.substring(0, json.lastIndexOf('}')) + ",\n  \"futureField\": true\n}";
		assertTrue(ModelJson.parse(withUnknown).isOk());
	}

	@Test
	public void rejectsTextThatIsNotJson() {
		assertRejected("not json");
	}

	@Test
	public void rejectsOtherSchema() {
		assertRejected("{\"schema\":2,\"ok\":true,\"kind\":\"class\",\"classes\":[]}");
	}

	private static void assertFormatFailure(String json, String field) {
		ParseResult result = ModelJson.parse(json);
		assertFalse(result.isOk());
		assertEquals("브리지 응답 형식 오류: " + field, result.getErrors().get(0).getMessage());
	}

	private static void assertRejected(String json) {
		try {
			ModelJson.parse(json);
			fail("ModelJsonException이 나야 한다: " + json);
		} catch (ModelJsonException expected) {
			// 기대한 결과
		}
	}

	/** offset == (line번째 줄이 시작하는 글자 순번) + col. 줄은 1부터, 칸은 0부터. */
	private static void assertOffsetMatchesLineCol(String where, String source, SourcePos pos) {
		int lineStart = 0;
		for (int line = 1; line < pos.getLine(); line++) {
			lineStart = source.indexOf('\n', lineStart) + 1;
			assertTrue(where + " 줄 번호가 원문보다 크다", lineStart > 0);
		}
		assertEquals(where + " " + pos, lineStart + pos.getCol(), pos.getOffset());
	}

	private static void assertRange(SourceRange range, int startLine, int startCol, int startOffset, int endLine, int endCol, int endOffset) {
		assertNotNull(range);
		assertEquals(new SourcePos(startLine, startCol, startOffset), range.getStart());
		assertEquals(new SourcePos(endLine, endCol, endOffset), range.getEnd());
	}

	private static List<String> classNames(ClassModel model) {
		List<String> names = new ArrayList<String>();
		for (ClassNode node : model.getClasses()) {
			names.add(node.getName());
		}
		return names;
	}

	private static List<String> styleKinds(List<StyleRule> styles) {
		List<String> kinds = new ArrayList<String>();
		for (StyleRule style : styles) {
			kinds.add(style.getKind());
		}
		return kinds;
	}

	private static List<String> styleNames(List<StyleRule> styles) {
		List<String> names = new ArrayList<String>();
		for (StyleRule style : styles) {
			names.add(style.getStyleName());
		}
		return names;
	}

	private static ClassNode classNamed(ClassModel model, String name) {
		for (ClassNode node : model.getClasses()) {
			if (node.getName().equals(name)) {
				return node;
			}
		}
		throw new AssertionError("클래스 없음: " + name);
	}

	private static List<SourceRange> collectRanges(ParseResult result) {
		List<SourceRange> ranges = new ArrayList<SourceRange>();
		for (ParseError error : result.getErrors()) {
			ranges.add(error.getRange());
		}
		ClassModel classModel = result.getClassModel();
		if (classModel != null) {
			for (ClassNode node : classModel.getClasses()) {
				if (node.getRange() != null) {
					ranges.add(node.getRange().getHead());
					ranges.add(node.getRange().getStatement());
				}
				for (Member member : node.getMembers()) {
					ranges.add(member.getRange());
				}
			}
			for (Relation relation : classModel.getRelations()) {
				ranges.add(relation.getRange());
			}
			for (NamespaceBlock block : classModel.getNamespaces()) {
				ranges.add(block.getRange());
			}
			for (StyleRule style : classModel.getStyles()) {
				ranges.add(style.getRange());
			}
			addCommentAndUnsupportedRanges(ranges, classModel.getComments(), classModel.getUnsupported());
		}
		SequenceModel sequenceModel = result.getSequenceModel();
		if (sequenceModel != null) {
			for (Participant participant : sequenceModel.getParticipants()) {
				ranges.add(participant.getRange());
			}
			for (SeqStatement statement : sequenceModel.getStatements()) {
				ranges.add(statement.getRange());
			}
			addCommentAndUnsupportedRanges(ranges, sequenceModel.getComments(), sequenceModel.getUnsupported());
		}
		List<SourceRange> present = new ArrayList<SourceRange>();
		for (SourceRange range : ranges) {
			if (range != null) {
				present.add(range);
			}
		}
		return present;
	}

	private static void addCommentAndUnsupportedRanges(List<SourceRange> ranges, List<Comment> comments, List<Unsupported> unsupported) {
		for (Comment comment : comments) {
			ranges.add(comment.getRange());
		}
		for (Unsupported item : unsupported) {
			ranges.add(item.getRange());
		}
	}
}
