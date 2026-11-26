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
		// classDef warm이 cssClass보다 먼저 나와 Mermaid 화면에서도 색이 붙지 않음
		assertEquals("*오리*", classText(m, "Duck"));
		assertEquals("<<interface>>\n*Flyer*", classText(m, "Flyer"));
		assertEquals("*Dog*\n--\n--\n+bark() void\nbg=#ff99ff", classText(m, "Dog"));
	}

	@Test
	public void example11InlineStyleMatchesMermaid() {
		// Mermaid 11.16.1로 같은 글을 그린 상자 색: 둘 다 fill rgb(221,221,255), stroke rgb(51,51,153)
		// Dog는 :::warm → classDef warm으로 #fdd가 먼저 붙고, cssClass "Dog" cool → classDef cool이 덮어쓴다
		ClassModel m = model("11-class-inline-style");
		assertEquals("*Dog*\nbg=#ddddff\nfg=#333399", classText(m, "Dog"));
		assertEquals("*Cat*\n--\n+int age\n--\nbg=#ddddff\nfg=#333399", classText(m, "Cat"));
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

	private static StyleRule style(String name, String props) {
		return new StyleRule("style", Arrays.asList(name), "style " + name + " " + props, null);
	}

	private static StyleRule classDef(String name, String props) {
		return new StyleRule("classDef", Arrays.asList(name), "classDef " + name + " " + props, null);
	}

	private static StyleRule cssClass(String styleName, String... names) {
		return new StyleRule("cssClass", Arrays.asList(names), "cssClass \"" + String.join(",", names) + "\" " + styleName, null);
	}

	private static List<String> dogColors(StyleRule... rules) {
		return ClassColors.resolve(Arrays.asList(rules)).get("Dog");
	}

	/** #105 A2: 문장 끝 `;`는 색 값에 들어가지 않는다. */
	@Test
	public void trailingSemicolonIsNotPartOfColor() {
		assertEquals(Arrays.asList("bg=#111111"), dogColors(style("Dog", "fill:#111;")));
		assertEquals(Arrays.asList("bg=#111111", "fg=#333333"), dogColors(style("Dog", "fill:#111,stroke:#333 ;")));
		assertEquals(Arrays.asList("bg=#ffdddd"), dogColors(cssClass("warm", "Dog"), classDef("warm", "fill:#fdd;")));
	}

	// 아래 기대값은 Mermaid 11.16.1로 같은 글을 그려 Dog 상자의 fill·stroke를 읽은 결과와 같다.

	@Test
	public void classDefOnlyColorsClassesTaggedBeforeIt() {
		assertEquals(null, dogColors(classDef("warm", "fill:#fdd"), cssClass("warm", "Dog")));
		assertEquals(Arrays.asList("bg=#ffdddd"), dogColors(cssClass("warm", "Dog"), classDef("warm", "fill:#fdd")));
	}

	@Test
	public void laterStatementWinsBetweenStyleAndClassDef() {
		assertEquals(Arrays.asList("bg=#ff99ff"),
				dogColors(cssClass("warm", "Dog"), classDef("warm", "fill:#fdd"), style("Dog", "fill:#f9f")));
		assertEquals(Arrays.asList("bg=#ffdddd"),
				dogColors(cssClass("warm", "Dog"), style("Dog", "fill:#f9f"), classDef("warm", "fill:#fdd")));
		assertEquals(Arrays.asList("bg=#ffdddd"),
				dogColors(style("Dog", "fill:#f9f"), cssClass("warm", "Dog"), classDef("warm", "fill:#fdd")));
	}

	@Test
	public void sameClassDefTwiceAddsUp() {
		assertEquals(Arrays.asList("bg=#ffdddd", "fg=#333333"),
				dogColors(cssClass("warm", "Dog"), classDef("warm", "fill:#fdd"), classDef("warm", "stroke:#333")));
		assertEquals(Arrays.asList("bg=#00ff00"),
				dogColors(cssClass("warm", "Dog"), classDef("warm", "fill:#fdd"), classDef("warm", "fill:#0f0")));
	}

	@Test
	public void inlineStyleNameComesFromStyleNameField() {
		StyleRule inline = new StyleRule("cssClass", Arrays.asList("Dog"), "warm", ":::warm", null);
		assertEquals(dogColors(cssClass("warm", "Dog"), classDef("warm", "fill:#fdd")),
				dogColors(inline, classDef("warm", "fill:#fdd")));
		assertEquals(Arrays.asList("bg=#ffdddd"), dogColors(inline, classDef("warm", "fill:#fdd")));
	}

	@Test
	public void laterStyleWins() {
		assertEquals(Arrays.asList("bg=#222222"), dogColors(style("Dog", "fill:#111"), style("Dog", "fill:#222")));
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
