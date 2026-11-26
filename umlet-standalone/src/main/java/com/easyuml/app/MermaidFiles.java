package com.easyuml.app;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

/**
 * Reads and writes Mermaid code files (.mmd). The code text is the whole saved state:
 * box positions travel inside it as {@code %% @layout} comments (docs/contracts/layout-comment.md).
 */
public final class MermaidFiles {

	public static final String EXTENSION = "mmd";

	/** Files above this size are refused. A 30-object diagram is a few KB. */
	static final long MAX_BYTES = 5L * 1024 * 1024;

	private static final char BOM = '﻿';

	private MermaidFiles() {}

	/**
	 * Requires: text != null
	 * Ensures:  result has no '\r' && result has no leading BOM
	 *           && result == text with one leading BOM removed, then every "\r\n" and every remaining lone '\r' replaced by "\n"
	 * Effects:  없음
	 * Contract: docs/contracts/parser-invocation.md (2절: 파일을 열 때 \r\n을 \n으로 바꾸는 일은 app이 한다)
	 */
	public static String normalize(String text) {
		String result = !text.isEmpty() && text.charAt(0) == BOM ? text.substring(1) : text;
		return result.replace("\r\n", "\n").replace('\r', '\n');
	}

	/**
	 * Purpose:  파일에서 코드창에 넣을 글을 읽는다.
	 * Requires: file != null
	 * Ensures:  result == normalize(file 내용을 UTF-8로 엄격하게 해석한 글)
	 *           파일이 없거나, MAX_BYTES보다 크거나, UTF-8이 아니면 IOException(한국어 이유)
	 * Effects:  file을 읽는다.
	 */
	public static String read(Path file) throws IOException {
		if (!Files.isRegularFile(file)) {
			throw new IOException("파일이 없습니다.");
		}
		if (Files.size(file) > MAX_BYTES) {
			throw new IOException("파일이 너무 큽니다(5MB 초과).");
		}
		byte[] bytes = Files.readAllBytes(file);
		try {
			String text = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(bytes))
					.toString();
			return normalize(text);
		} catch (CharacterCodingException e) {
			throw new IOException("UTF-8로 저장된 파일이 아닙니다. 메모장 등에서 UTF-8로 다시 저장한 뒤 열어 주세요.", e);
		}
	}

	/**
	 * Purpose:  코드창 글을 그대로 저장한다. 쓰는 도중 실패해도 기존 파일이 반쯤 덮이지 않게 한다.
	 * Requires: file != null && text != null
	 * Ensures:  정상 반환이면 file 내용 == text의 UTF-8 바이트(BOM 없음) && read(file) == normalize(text)
	 *           text의 UTF-8 바이트 수 > MAX_BYTES이면 IOException(read와 같은 뜻의 한국어 이유)이고 임시 파일도 만들지 않는다.
	 *           실패하면 IOException이고 기존 file은 그대로다.
	 * Effects:  file과 같은 폴더에 임시 파일을 만들었다가 file 자리로 옮긴다.
	 */
	public static void write(Path file, String text) throws IOException {
		final byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		requireSavable(bytes.length);
		replace(file, temp -> Files.write(temp, bytes));
	}

	/**
	 * Purpose:  저장하기 전에(위치 주석을 적기 전에) 저장할 수 있는 크기인지 본다.
	 * Requires: text != null
	 * Ensures:  text의 UTF-8 바이트 수 <= MAX_BYTES이면 정상 반환, 아니면 write와 같은 IOException
	 * Effects:  없음
	 */
	public static void checkSavable(String text) throws IOException {
		requireSavable(text.getBytes(StandardCharsets.UTF_8).length);
	}

	/** read가 거부하는 크기는 저장하지 않는다. 저장하면 다시 열 수 없는 파일이 된다. */
	private static void requireSavable(long bytes) throws IOException {
		if (bytes > MAX_BYTES) {
			throw new IOException("코드가 너무 큽니다(5MB 초과). 5MB를 넘는 파일은 다시 열 수 없어 저장하지 않았습니다.");
		}
	}

	/** Writes the content of a temporary file. */
	interface TempWriter {
		void writeTo(Path temp) throws Exception;
	}

	/**
	 * Purpose:  파일을 통째로 바꾼다. 같은 폴더의 임시 파일에 다 쓴 뒤 옮기므로, 실패해도 기존 파일이 반쯤 덮이지 않는다.
	 * Requires: file != null && writer != null
	 * Ensures:  정상 반환이면 file 내용 == writer가 임시 파일에 쓴 내용. 기존 file이 있었으면 그 POSIX 권한을 유지한다.
	 *           실패하면 IOException이고 기존 file은 그대로이며 임시 파일은 남지 않는다.
	 * Effects:  file 폴더에 ".<이름>.<숫자>.tmp" 파일을 만들었다가 file 자리로 옮긴다.
	 */
	static void replace(Path file, TempWriter writer) throws IOException {
		Path target = file.toAbsolutePath();
		Path dir = target.getParent();
		if (dir == null || !Files.isDirectory(dir)) {
			throw new IOException("저장할 폴더가 없습니다.");
		}
		Path temp = dir.resolve("." + target.getFileName() + "." + System.nanoTime() + ".tmp");
		try {
			Files.newOutputStream(temp, StandardOpenOption.CREATE_NEW).close(); // 기본 권한(umask)으로 만든다
			copyPermissions(target, temp);
			try {
				writer.writeTo(temp);
			} catch (IOException e) {
				throw e;
			} catch (Exception e) {
				throw new IOException(e.getMessage(), e);
			}
			try {
				Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	private static void copyPermissions(Path from, Path to) {
		if (!Files.exists(from)) {
			return;
		}
		try {
			Files.setPosixFilePermissions(to, Files.getPosixFilePermissions(from));
		} catch (UnsupportedOperationException | IOException e) {
			// Windows 등 POSIX 권한이 없는 곳: 기본 권한을 그대로 쓴다.
		}
	}

	/**
	 * Requires: file != null
	 * Ensures:  file 이름이 ".mmd"로 끝나면(대소문자 무시) result == file, 아니면 result == 같은 폴더의 (이름 + ".mmd")
	 * Effects:  없음
	 */
	public static File withExtension(File file) {
		return isMermaidFile(file) ? file : new File(file.getPath() + "." + EXTENSION);
	}

	/**
	 * Ensures: result == (file != null && file 이름이 ".mmd"로 끝남, 대소문자 무시)
	 * Effects: 없음
	 */
	public static boolean isMermaidFile(File file) {
		return file != null && file.getName().toLowerCase(Locale.ROOT).endsWith("." + EXTENSION);
	}

	/**
	 * Ensures: file 이름에 확장자(마지막 '.' 뒤, 이름 맨 앞 '.' 제외)가 있으면 그것을 newExtension으로 바꾼 같은 폴더의 파일,
	 *          없으면 이름 뒤에 "." + newExtension을 붙인 파일
	 * Effects: 없음
	 */
	static File replaceExtension(File file, String newExtension) {
		String name = file.getName();
		int dot = name.lastIndexOf('.');
		String base = dot > 0 ? name.substring(0, dot) : name;
		return new File(file.getParentFile(), base + "." + newExtension);
	}

	/**
	 * Ensures: 두 파일이 같은 경로를 가리키면 true(가능하면 실제 경로로 비교, 실패하면 절대 경로로 비교). 하나라도 null이면 false.
	 * Effects: 파일 시스템에서 경로를 확인한다.
	 */
	static boolean sameFile(File first, File second) {
		if (first == null || second == null) {
			return false;
		}
		try {
			return first.getCanonicalFile().equals(second.getCanonicalFile());
		} catch (IOException e) {
			return first.getAbsoluteFile().equals(second.getAbsoluteFile());
		}
	}
}
