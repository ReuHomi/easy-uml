package com.easyuml.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.baselet.standalone.gui.StandaloneGUI;

public class ApplicationNameTest {
	@Test
	public void displaysEasyUml() {
		assertEquals("easy-uml", StandaloneGUI.APPLICATION_NAME);
	}
}
