package com.easyuml.parser;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.util.List;

import com.easyuml.parser.model.ClassModel;
import com.easyuml.parser.model.ParseError;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.SequenceModel;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;

/**
 * 파서 결과(모델 JSON 글)를 모델 객체로 읽는다. 이 저장소의 Java 코드에서 JSON을 다루는 곳은 이 클래스뿐이다.
 *
 * Contract: docs/contracts/model-json.md
 */
public final class ModelJson {

	private static final int SCHEMA = 1;
	private static final Gson GSON = new Gson();
	private static final Type ERROR_LIST = TypeToken.getParameterized(List.class, ParseError.class).getType();

	private ModelJson() {}

	/**
	 * Purpose:  브리지가 돌려준 JSON 글을 다른 영역이 쓰는 모델 객체로 바꾼다.
	 * Requires: json은 약속 문서 형식의 JSON 글
	 * Ensures:  결과의 모든 칸이 json의 같은 이름 칸과 같다. schema == 1
	 *           json이 JSON이 아니거나 형식이 맞지 않거나 schema != 1이면 ModelJsonException을 던진다.
	 * Effects:  없음
	 * Contract: docs/contracts/model-json.md
	 */
	public static ParseResult parse(String json) {
		try {
			JsonObject root = JsonParser.parseString(json).getAsJsonObject();
			if (requireNumber(root, "schema").getAsBigDecimal().compareTo(BigDecimal.valueOf(SCHEMA)) != 0) {
				throw new ModelJsonException("schema가 " + SCHEMA + "이 아니다: " + root.get("schema"));
			}
			if (!requireBoolean(root, "ok")) {
				List<ParseError> errors = GSON.fromJson(root.get("errors"), ERROR_LIST);
				if (errors == null || errors.isEmpty()) {
					throw new ModelJsonException("ok가 false인데 errors가 비어 있다");
				}
				return new ParseResult(SCHEMA, false, null, errors, null, null);
			}
			JsonElement kind = root.get("kind");
			String kindText = kind != null && kind.isJsonPrimitive() ? kind.getAsString() : null;
			if ("class".equals(kindText)) {
				ClassModel model = GSON.fromJson(root, ClassModel.class);
				return new ParseResult(SCHEMA, true, kindText, null, model, null);
			}
			if ("sequence".equals(kindText)) {
				SequenceModel model = GSON.fromJson(root, SequenceModel.class);
				return new ParseResult(SCHEMA, true, kindText, null, null, model);
			}
			throw new ModelJsonException("알 수 없는 kind: " + kind);
		} catch (JsonParseException | IllegalStateException | ClassCastException | NumberFormatException | UnsupportedOperationException e) {
			throw new ModelJsonException("모델 JSON 형식이 아니다: " + e.getMessage(), e);
		}
	}

	private static JsonPrimitive requireNumber(JsonObject root, String name) {
		JsonElement element = root.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			throw new ModelJsonException("'" + name + "' 칸이 수가 아니다: " + element);
		}
		return element.getAsJsonPrimitive();
	}

	private static boolean requireBoolean(JsonObject root, String name) {
		JsonElement element = root.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
			throw new ModelJsonException("'" + name + "' 칸이 참·거짓 값이 아니다: " + element);
		}
		return element.getAsBoolean();
	}
}
