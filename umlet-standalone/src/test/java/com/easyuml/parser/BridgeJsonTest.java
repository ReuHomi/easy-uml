package com.easyuml.parser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Paths;

import org.junit.Test;

import com.easyuml.parser.model.ParseResult;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class BridgeJsonTest {

	@Test
	public void parseRequestIsOneLineAndKeepsText() {
		String text = "classDiagram\n  class 동물\r ";
		String request = ModelJson.parseRequest(5, text);
		assertFalse(request.contains("\n"));
		assertFalse(request.contains("\r"));
		JsonObject read = JsonParser.parseString(request).getAsJsonObject();
		assertEquals(5, read.get("id").getAsLong());
		assertEquals("parse", read.get("op").getAsString());
		assertEquals(text, read.get("text").getAsString());
	}

	@Test
	public void helloRequestHasIdAndOp() {
		JsonObject read = JsonParser.parseString(ModelJson.helloRequest(1)).getAsJsonObject();
		assertEquals(1, read.get("id").getAsLong());
		assertEquals("hello", read.get("op").getAsString());
	}

	@Test
	public void helloResponseIsRead() {
		BridgeResponse response = ModelJson.parseResponse("{\"id\":1,\"op\":\"hello\",\"bridge\":\"1.0.0\",\"mermaid\":\"12.0.0\",\"schema\":1}");
		assertEquals(Long.valueOf(1), response.getId());
		assertEquals("hello", response.getOp());
		assertEquals("1.0.0", response.getBridge());
		assertEquals("12.0.0", response.getMermaid());
		assertEquals(1, response.getSchema());
	}

	@Test
	public void parseResponseResultEqualsModelJsonParse() {
		String json = ExampleFiles.load(ExampleFiles.locateDirectory()).get("01-class-basic")[1];
		BridgeResponse response = ModelJson.parseResponse("{\"id\":2,\"op\":\"parse\",\"ms\":3,\"result\":" + json + "}");
		assertEquals(Long.valueOf(2), response.getId());
		assertEquals("parse", response.getOp());
		assertEquals(ModelJson.parse(json), response.getResult());
	}

	@Test
	public void errorResponseWithNullId() {
		BridgeResponse response = ModelJson.parseResponse("{\"id\":null,\"op\":\"error\",\"message\":\"m\"}");
		assertNull(response.getId());
		assertEquals("error", response.getOp());
		assertEquals("m", response.getMessage());
	}

	@Test(expected = ModelJsonException.class)
	public void notJsonIsRejected() {
		ModelJson.parseResponse("not json");
	}

	@Test(expected = ModelJsonException.class)
	public void unknownOpIsRejected() {
		ModelJson.parseResponse("{\"id\":1,\"op\":\"other\"}");
	}

	@Test
	public void missingCommandGivesStartFailure() {
		NodeMermaidParser parser = new NodeMermaidParser("easyuml-no-such-command", Paths.get(System.getProperty("java.io.tmpdir")), 2000, 1000);
		try {
			ParseResult result = parser.parse("classDiagram\n");
			assertFalse(result.isOk());
			String message = result.getErrors().get(0).getMessage();
			assertTrue(message, message.startsWith("파서를 시작하지 못했다"));
		} finally {
			parser.close();
		}
	}
}
