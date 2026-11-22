package com.easyuml.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class MermaidFilesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static final String CODE = "classDiagram\n  %% @layout 동물 120 80\n  class 동물\n  동물 <|-- 개\n";

	@Test
	public void normalizeTurnsEveryLineBreakIntoNewlineAndDropsTheBom() {
		assertEquals("a\nb\nc\nd", MermaidFiles.normalize("﻿a\r\nb\rc\nd"));
		assertEquals("", MermaidFiles.normalize(""));
		assertEquals(CODE, MermaidFiles.normalize(CODE));
		assertEquals("x﻿", MermaidFiles.normalize("x﻿"));
	}

	@Test
	public void writeThenReadGivesTheSameText() throws Exception {
		Path file = folder.getRoot().toPath().resolve("picture.mmd");
		MermaidFiles.write(file, CODE);
		assertArrayEquals(CODE.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(file));
		assertEquals(CODE, MermaidFiles.read(file));
	}

	@Test
	public void writeReplacesAnExistingFileAndLeavesNoTemporaryFile() throws Exception {
		Path file = folder.getRoot().toPath().resolve("a.mmd");
		MermaidFiles.write(file, "old text that is longer than the new one");
		MermaidFiles.write(file, CODE);
		assertEquals(CODE, MermaidFiles.read(file));
		assertEquals(1, folder.getRoot().list().length);
	}

	@Test
	public void writeKeepsThePermissionsOfAnExistingFile() throws Exception {
		Path file = folder.getRoot().toPath().resolve("shared.mmd");
		Files.write(file, "old".getBytes(StandardCharsets.UTF_8));
		Set<PosixFilePermission> permissions;
		try {
			permissions = PosixFilePermissions.fromString("rw-r--r--");
			Files.setPosixFilePermissions(file, permissions);
		} catch (UnsupportedOperationException e) {
			Assume.assumeTrue("POSIX 권한이 없는 파일 시스템", false);
			return;
		}
		MermaidFiles.write(file, CODE);
		assertEquals(permissions, Files.getPosixFilePermissions(file));
	}

	@Test
	public void readNormalizesWindowsLineBreaksAndBom() throws Exception {
		Path file = folder.getRoot().toPath().resolve("windows.mmd");
		Files.write(file, ("﻿" + CODE.replace("\n", "\r\n")).getBytes(StandardCharsets.UTF_8));
		assertEquals(CODE, MermaidFiles.read(file));
	}

	@Test
	public void readRefusesTextThatIsNotUtf8() throws Exception {
		Path file = folder.getRoot().toPath().resolve("cp949.mmd");
		Files.write(file, "classDiagram\nclass 동물".getBytes("MS949"));
		try {
			MermaidFiles.read(file);
			fail("UTF-8이 아닌 파일은 거절해야 한다");
		} catch (IOException e) {
			assertTrue(e.getMessage().contains("UTF-8"));
		}
	}

	@Test
	public void readRefusesMissingAndTooLargeFiles() throws Exception {
		try {
			MermaidFiles.read(folder.getRoot().toPath().resolve("none.mmd"));
			fail("없는 파일");
		} catch (IOException e) {
			assertEquals("파일이 없습니다.", e.getMessage());
		}
		Path big = folder.getRoot().toPath().resolve("big.mmd");
		Files.write(big, new byte[(int) MermaidFiles.MAX_BYTES + 1]);
		try {
			MermaidFiles.read(big);
			fail("너무 큰 파일");
		} catch (IOException e) {
			assertTrue(e.getMessage().contains("너무 큽니다"));
		}
	}

	@Test
	public void writeFailsWhenTheFolderIsMissing() {
		try {
			MermaidFiles.write(folder.getRoot().toPath().resolve("missing").resolve("a.mmd"), CODE);
			fail("폴더가 없으면 실패해야 한다");
		} catch (IOException e) {
			assertEquals("저장할 폴더가 없습니다.", e.getMessage());
		}
	}

	@Test
	public void extensionHelpers() {
		assertEquals(new File("dir/a.mmd"), MermaidFiles.withExtension(new File("dir/a")));
		assertEquals(new File("dir/a.MMD"), MermaidFiles.withExtension(new File("dir/a.MMD")));
		assertEquals(new File("dir/a.txt.mmd"), MermaidFiles.withExtension(new File("dir/a.txt")));
		assertTrue(MermaidFiles.isMermaidFile(new File("b.Mmd")));
		assertFalse(MermaidFiles.isMermaidFile(new File("b.uxf")));
		assertFalse(MermaidFiles.isMermaidFile(null));
		assertEquals(new File("dir", "a.png"), MermaidFiles.replaceExtension(new File("dir/a.mmd"), "png"));
		assertEquals(new File("dir", "a.png"), MermaidFiles.replaceExtension(new File("dir/a"), "png"));
		assertEquals(new File(".hidden.png"), MermaidFiles.replaceExtension(new File(".hidden"), "png"));
	}

	@Test
	public void sameFileComparesResolvedPaths() throws Exception {
		File file = folder.newFile("x.mmd");
		assertTrue(MermaidFiles.sameFile(file, new File(file.getParentFile(), "./x.mmd")));
		assertFalse(MermaidFiles.sameFile(file, folder.newFile("y.mmd")));
		assertFalse(MermaidFiles.sameFile(file, null));
		assertFalse(MermaidFiles.sameFile(null, null));
	}
}
