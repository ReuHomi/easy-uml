package com.easyuml.classdiagram;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.FakeMermaidParser;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ClassNode;
import com.easyuml.parser.model.Relation;
import com.easyuml.parser.model.StyleRule;

/**
 * 약속 예시(docs/contracts/examples)를 가짜 파서로 읽어 패널 글을 확인한다.
 */
public class PanelBuilderExamplesTest {

	private static Map<String, String[]> examples;
	private static MermaidParser parser;

	@BeforeClass
	public static void setUp() {
		examples = ExampleFiles.load(ExampleFiles.locateDirectory());
		parser = FakeMermaidParser.fromRepository();
	}

	private static ClassModel model(String example) {
		return parser.parse(examples.get(example)[0]).getClassModel();
	}

	private static ClassNode node(ClassModel model, String name) {
		for (ClassNode node : model.getClasses()) {
			if (node.getName().equals(name)) {
				return node;
			}
		}
		throw new AssertionError("no class " + name);
	}

	private static String classText(ClassModel model, String name) {
		List<String> colors = ClassColors.resolve(model.getStyles()).get(name);
		return ClassTextBuilder.panelText(node(model, name), colors == null ? Collections.<String> emptyList() : colors);
	}

	@Test
	public void example01ClassWithMembers() {
		ClassModel m = model("01-class-basic");
		assertEquals("*Animal*\n--\n+String name\n-int age\n--\n+eat(food) void", classText(m, "Animal"));
		assertEquals("*Dog*", classText(m, "Dog"));
	}

	@Test
	public void example04ExtrasAndColors() {
		ClassModel m = model("04-class-extras");
		assertEquals("*Box<T>*", classText(m, "Box"));
		assertEquals("*오리*\nbg=#ffdddd", classText(m, "Duck"));
		assertEquals("<<interface>>\n*Flyer*", classText(m, "Flyer"));
		assertEquals("*Dog*\n--\n--\n+bark() void\nbg=#ff99ff", classText(m, "Dog"));
	}

	@Test
	public void example02RelationNotation() {
		List<Relation> r = model("02-class-relations").getRelations();
		assertEquals("lt=->\nm1=1\nm2=*\n소유", RelationTextBuilder.panelText(r.get(0)));
		assertEquals("lt=<<<<<-", RelationTextBuilder.panelText(r.get(1)));
		assertEquals("lt=<<<<-", RelationTextBuilder.panelText(r.get(2)));
		assertEquals("lt=.>\n사용", RelationTextBuilder.panelText(r.get(3)));
		assertEquals("lt=<<.", RelationTextBuilder.panelText(r.get(4)));
		assertEquals("lt=-", RelationTextBuilder.panelText(r.get(5)));
	}

	@Test
	public void example10LollipopNameOnCircleEnd() {
		List<Relation> r = model("10-class-lollipop").getRelations();
		assertEquals("lt=()-\nm1=Drivable", RelationTextBuilder.panelText(r.get(0)));
		assertEquals("lt=-()\nm2=Serializable", RelationTextBuilder.panelText(r.get(1)));
	}

	@Test
	public void lollipopNameJoinsCardinality() {
		Relation r = new Relation(0, "Car", "Serializable", "none", "lollipop", "solid", null, "1", "0..1", null);
		assertEquals("lt=-()\nm1=1\nm2=Serializable 0..1", RelationTextBuilder.panelText(r));
	}

	@Test
	public void relationTextIsEscaped() {
		Relation r = new Relation(0, "A", "B", "none", "none", "solid", "<<use>>", null, null, null);
		assertEquals("lt=-\n\\<<use\\>>", RelationTextBuilder.panelText(r));
	}

	@Test
	public void styleBeatsClassDefWhateverTheOrder() {
		List<StyleRule> before = Arrays.asList(
				new StyleRule("style", Arrays.asList("Dog"), "style Dog fill:#f9f", null),
				new StyleRule("classDef", Arrays.asList("warm"), "classDef warm fill:#fdd,stroke:#333", null),
				new StyleRule("cssClass", Arrays.asList("Dog"), "cssClass \"Dog\" warm", null));
		assertEquals(Arrays.asList("bg=#ff99ff", "fg=#333333"), ClassColors.resolve(before).get("Dog"));

		List<StyleRule> after = Arrays.asList(before.get(1), before.get(2), before.get(0));
		assertEquals(Arrays.asList("bg=#ff99ff", "fg=#333333"), ClassColors.resolve(after).get("Dog"));
	}

	@Test
	public void laterStatementOfSameKindWins() {
		List<StyleRule> rules = Arrays.asList(
				new StyleRule("classDef", Arrays.asList("warm"), "classDef warm fill:#fdd", null),
				new StyleRule("classDef", Arrays.asList("cool"), "classDef cool fill:#0ff", null),
				new StyleRule("cssClass", Arrays.asList("Dog"), "cssClass \"Dog\" warm", null),
				new StyleRule("cssClass", Arrays.asList("Dog"), "cssClass \"Dog\" cool", null),
				new StyleRule("style", Arrays.asList("Cat"), "style Cat fill:#111", null),
				new StyleRule("style", Arrays.asList("Cat"), "style Cat fill:#222", null));
		Map<String, List<String>> colors = ClassColors.resolve(rules);
		assertEquals(Arrays.asList("bg=#00ffff"), colors.get("Dog"));
		assertEquals(Arrays.asList("bg=#222222"), colors.get("Cat"));
	}

	@Test
	public void unknownClassDefAndOtherPropertiesGiveNoColor() {
		List<StyleRule> rules = Arrays.asList(
				new StyleRule("cssClass", Arrays.asList("Dog"), "cssClass \"Dog\" missing", null),
				new StyleRule("style", Arrays.asList("Cat"), "style Cat stroke-width:4px", null));
		Map<String, List<String>> colors = ClassColors.resolve(rules);
		assertFalse(colors.containsKey("Dog"));
		assertFalse(colors.containsKey("Cat"));
		assertTrue(ClassColors.resolve(Collections.<StyleRule> emptyList()).isEmpty());
	}
}
