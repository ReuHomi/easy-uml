package com.easyuml.parser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * 약속 예시 폴더(docs/contracts/examples)의 .mmd·.json 쌍을 찾고 읽는다.
 */
public final class ExampleFiles {

	private static final String MMD = ".mmd";
	private static final String JSON = ".json";

	private ExampleFiles() {}

	/**
	 * Purpose:  작업 폴더가 모듈 폴더이든 저장소 루트이든 예시 폴더를 찾는다.
	 * Ensures:  result는 user.dir 또는 그 조상 폴더 아래의 docs/contracts/examples 폴더 중 가장 가까운 것.
	 *           그런 폴더가 없으면 IllegalStateException을 던진다.
	 * Effects:  시스템 속성 user.dir과 파일 시스템을 읽는다.
	 */
	public static Path locateDirectory() {
		Path start = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
		for (Path dir = start; dir != null; dir = dir.getParent()) {
			Path candidate = dir.resolve("docs").resolve("contracts").resolve("examples");
			if (Files.isDirectory(candidate)) {
				return candidate;
			}
		}
		throw new IllegalStateException("docs/contracts/examples 폴더를 찾지 못했다: " + start);
	}

	/**
	 * Purpose:  예시 쌍을 이름으로 묶어 읽는다.
	 * Requires: dir은 읽을 수 있는 폴더
	 * Ensures:  result의 키 == dir 안 .mmd·.json 파일의 확장자 없는 이름들, 이름 순.
	 *           result.get(n) == {n.mmd의 UTF-8 글, n.json의 UTF-8 글}.
	 *           짝이 없는 .mmd 또는 .json이 있으면 IllegalStateException을 던진다. 다른 확장자 파일은 무시한다.
	 * Effects:  파일 시스템을 읽는다. 읽기 실패는 UncheckedIOException으로 던진다.
	 */
	public static Map<String, String[]> load(Path dir) {
		Map<String, String[]> sorted = new TreeMap<String, String[]>();
		try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
			for (Path file : files) {
				Path namePath = file.getFileName();
				String fileName = namePath == null ? "" : namePath.toString();
				int slot = fileName.endsWith(MMD) ? 0 : fileName.endsWith(JSON) ? 1 : -1;
				if (slot < 0) {
					continue;
				}
				String name = fileName.substring(0, fileName.length() - (slot == 0 ? MMD : JSON).length());
				String[] pair = sorted.get(name);
				if (pair == null) {
					pair = new String[2];
					sorted.put(name, pair);
				}
				pair[slot] = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		for (Map.Entry<String, String[]> entry : sorted.entrySet()) {
			if (entry.getValue()[0] == null || entry.getValue()[1] == null) {
				throw new IllegalStateException("짝이 없는 예시 파일: " + entry.getKey());
			}
		}
		return new LinkedHashMap<String, String[]>(sorted);
	}
}
