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

	/** 이슈 #110 A9: 열 수 없는 크기의 글은 저장하지 않고, 기존 파일과 폴더는 그대로 둔다. */
	@Test
	public void writeRefusesTextLargerThanReadAcceptsAndKeepsTheOldFile() throws Exception {
		Path file = folder.getRoot().toPath().resolve("big.mmd");
		Files.write(file, "old".getBytes(StandardCharsets.UTF_8));
		try {
			MermaidFiles.write(file, repeat('a', MermaidFiles.MAX_BYTES + 1));
			fail("너무 큰 글을 저장했다");
		} catch (IOException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("5MB"));
		}
		assertEquals("old", MermaidFiles.read(file));
		assertEquals("임시 파일이 남으면 안 된다", 1, folder.getRoot().list().length);
	}

	/** 바이트 수로 잰다: 한글 한 글자는 UTF-8로 3바이트라 글자 수가 한도보다 적어도 거부한다. */
	@Test
	public void writeCountsUtf8BytesNotCharacters() throws Exception {
		Path file = folder.getRoot().toPath().resolve("korean.mmd");
		String text = repeat('가', MermaidFiles.MAX_BYTES / 3 + 1); // 글자 수는 한도의 1/3, 바이트는 한도 + 2
		try {
			MermaidFiles.write(file, text);
			fail("UTF-8 바이트가 한도를 넘는 글을 저장했다");
		} catch (IOException expected) {
			// 거부가 맞다
		}
		assertFalse(Files.exists(file));
	}

	/** 경계: 정확히 MAX_BYTES인 글은 저장되고 다시 열린다. */
	@Test
	public void textOfExactlyMaxBytesIsSavedAndReopens() throws Exception {
		Path file = folder.getRoot().toPath().resolve("edge.mmd");
		String text = repeat('a', MermaidFiles.MAX_BYTES);
		MermaidFiles.checkSavable(text);
		MermaidFiles.write(file, text);
		assertEquals(MermaidFiles.MAX_BYTES, Files.size(file));
		assertEquals(text, MermaidFiles.read(file));
		try {
			MermaidFiles.checkSavable(text + "a");
			fail("한도 + 1바이트를 저장할 수 있다고 했다");
		} catch (IOException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("5MB"));
		}
	}

	private static String repeat(char c, long count) {
		char[] chars = new char[(int) count];
		java.util.Arrays.fill(chars, c);
		return new String(chars);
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
