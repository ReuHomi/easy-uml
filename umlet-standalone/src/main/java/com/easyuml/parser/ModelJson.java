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
	 * Ensures:  schema == 1이고 성공 응답의 kind와 필수 목록 칸이 유효하면 결과 칸이 json과 같다.
	 *           kind가 class·sequence 문자열이 아니거나 필수 목록 칸이 배열이 아니면 "브리지 응답 형식 오류: <field>"인 실패 결과이다.
	 *           JSON 문법 오류이거나 schema != 1이면 ModelJsonException을 던진다.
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
			if (kind == null || !kind.isJsonPrimitive() || !kind.getAsJsonPrimitive().isString()) {
				return ParseResult.failure("브리지 응답 형식 오류: kind");
			}
			String kindText = kind.getAsString();
			String[] arrays;
			switch (kindText) {
				case "class":
					arrays = new String[] {"classes", "relations", "namespaces", "styles", "comments", "unsupported"};
					break;
				case "sequence":
					arrays = new String[] {"participants", "statements", "comments", "unsupported"};
					break;
				default:
					return ParseResult.failure("브리지 응답 형식 오류: kind");
			}
			for (String field : arrays) {
				JsonElement value = root.get(field);
				if (value == null || !value.isJsonArray()) {
					return ParseResult.failure("브리지 응답 형식 오류: " + field);
				}
			}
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

	/**
	 * Purpose:  브리지에 보낼 버전 확인 요청 한 줄을 만든다.
	 * Ensures:  result는 줄바꿈이 없는 JSON 글 {"id":id,"op":"hello"}
	 * Effects:  없음
	 * Contract: docs/parser/bridge-protocol.md
	 */
	static String helloRequest(long id) {
		JsonObject request = new JsonObject();
		request.addProperty("id", id);
		request.addProperty("op", "hello");
		return request.toString();
	}

	/**
	 * Purpose:  브리지에 보낼 해석 요청 한 줄을 만든다. 글 안의 줄바꿈은 이스케이프되어 요청이 한 줄로 남는다.
	 * Requires: text != null
	 * Ensures:  result에 줄바꿈 문자(\n, \r)가 없다
	 *           && JSON으로 읽으면 id == id && op == "parse" && text == text
	 * Effects:  없음
	 * Contract: docs/parser/bridge-protocol.md
	 */
	static String parseRequest(long id, String text) {
		if (text == null) {
			throw new NullPointerException("text");
		}
		JsonObject request = new JsonObject();
		request.addProperty("id", id);
		request.addProperty("op", "parse");
		request.addProperty("text", text);
		return request.toString();
	}

	/**
	 * Purpose:  브리지 응답 한 줄을 읽는다.
	 * Requires: line은 입출력 문서 4절 형식의 응답 한 줄
	 * Ensures:  result.getOp() == "hello" ==> getBridge, getMermaid, getSchema가 응답 값과 같다
	 *           result.getOp() == "parse" ==> getResult().equals(ModelJson.parse(응답의 result 칸을 JSON 글로 쓴 것))
	 *           result.getOp() == "error" ==> getMessage()가 응답 값과 같다
	 *           응답의 id가 null ==> result.getId() == null
	 *           line이 JSON이 아니거나, op가 셋 중 하나가 아니거나, 칸이 빠졌으면 ModelJsonException을 던진다.
	 * Effects:  없음
	 * Contract: docs/parser/bridge-protocol.md
	 */
	static BridgeResponse parseResponse(String line) {
		try {
			JsonObject root = JsonParser.parseString(line).getAsJsonObject();
			JsonElement idElement = root.get("id");
			if (idElement == null) {
				throw new ModelJsonException("'id' 칸이 없다");
			}
			Long id = idElement.isJsonNull() ? null : Long.valueOf(requireNumber(root, "id").getAsBigDecimal().longValueExact());
			String op = requireString(root, "op");
			if ("hello".equals(op)) {
				String bridge = requireString(root, "bridge");
				String mermaid = requireString(root, "mermaid");
				int schema = requireNumber(root, "schema").getAsBigDecimal().intValueExact();
				return new BridgeResponse(id, op, bridge, mermaid, schema, null, null);
			}
			if ("parse".equals(op)) {
				JsonElement result = root.get("result");
				if (result == null || !result.isJsonObject()) {
					throw new ModelJsonException("'result' 칸이 객체가 아니다: " + result);
				}
				return new BridgeResponse(id, op, null, null, 0, null, parse(result.toString()));
			}
			if ("error".equals(op)) {
				return new BridgeResponse(id, op, null, null, 0, requireString(root, "message"), null);
			}
			throw new ModelJsonException("알 수 없는 op: " + op);
		} catch (JsonParseException | IllegalStateException | ClassCastException | ArithmeticException | NumberFormatException | UnsupportedOperationException e) {
			throw new ModelJsonException("브리지 응답 형식이 아니다: " + e.getMessage(), e);
		}
	}

	private static String requireString(JsonObject root, String name) {
		JsonElement element = root.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
			throw new ModelJsonException("'" + name + "' 칸이 문자열이 아니다: " + element);
		}
		return element.getAsString();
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
