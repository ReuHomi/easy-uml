package com.easyuml.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;

import org.junit.Before;
import org.junit.Test;

import com.baselet.control.enums.Program;
import com.baselet.control.enums.RuntimeType;

public class SwingDialogsTest {

	@Before
	public void initializeUmlet() {
		if (!Program.isInitialized()) {
			Program.init("test", RuntimeType.BATCH);
		}
	}

	@Test
	public void oneOpenWindowOffersBothFormatsAndStartsWithEither() {
		JFileChooser chooser = new SwingDialogs(null).openChooser();
		FileFilter[] filters = chooser.getChoosableFileFilters();

		assertEquals("지원하는 파일, .mmd, .uxf 세 가지만 있다(모든 파일 없음)", 3, filters.length);
		assertFalse(chooser.isAcceptAllFileFilterUsed());
		assertTrue("UMLet 열기 창처럼 여러 파일을 고를 수 있다", chooser.isMultiSelectionEnabled());
		assertSame("처음에는 지원하는 파일 전체가 보인다", filters[0], chooser.getFileFilter());

		FileFilter supported = filters[0];
		assertTrue(supported.accept(new File("a.mmd")));
		assertTrue(supported.accept(new File("A.MMD")));
		assertTrue(supported.accept(new File("b.uxf")));
		assertFalse(supported.accept(new File("c.txt")));

		FileFilter mermaid = filters[1];
		assertTrue(mermaid.accept(new File("a.mmd")));
		assertFalse(mermaid.accept(new File("b.uxf")));

		FileFilter umlet = filters[2];
		assertTrue(umlet.accept(new File("b.uxf")));
		assertFalse(umlet.accept(new File("a.mmd")));
		assertTrue("형식 이름에서 .uxf는 그림만 열린다고 알린다", umlet.getDescription().contains("그림만"));
	}
}
