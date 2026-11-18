package com.easyuml.sequence;

import java.util.ArrayList;
import java.util.List;

import com.easyuml.parser.ExampleFiles;
import com.easyuml.parser.FakeMermaidParser;
import com.easyuml.parser.MermaidParser;
import com.easyuml.parser.model.ParseResult;
import com.easyuml.parser.model.Participant;
import com.easyuml.parser.model.SeqStatement;
import com.easyuml.parser.model.SequenceModel;
import com.easyuml.classdiagram.ElementSpec;
import com.easyuml.classdiagram.TextMeasurer;

/** 테스트 입력: 약속 예시를 가짜 파서로 해석한 모델과, 손으로 만드는 모델. */
final class Examples {

	private static final MermaidParser PARSER = FakeMermaidParser.fromRepository();

	private Examples() {}

	/** 예시 이름(예: "07-seq-blocks")의 .mmd를 가짜 파서로 해석한 시퀀스 모델 */
	static SequenceModel model(String exampleName) {
		String text = ExampleFiles.load(ExampleFiles.locateDirectory()).get(exampleName)[0];
		ParseResult result = PARSER.parse(text);
		if (!result.isOk() || !"sequence".equals(result.getKind())) {
			throw new IllegalStateException("시퀀스 예시가 아님: " + exampleName);
		}
		return result.getSequenceModel();
	}

	static Participant participant(String name, String label, String type) {
		return new Participant(name, label, type, true, null);
	}

	static SeqStatement message(String from, String to, String lineType, String text) {
		return new SeqStatement("message", from, to, lineType, text, null, null, null, null, null);
	}

	static SequenceModel model(List<Participant> participants, List<SeqStatement> statements) {
		return new SequenceModel(participants, statements, null, null);
	}

	/** 기존 모델에 참여자·문장을 더하거나 뺀 새 모델 */
	static SequenceModel edit(SequenceModel base, List<Participant> addParticipants, List<SeqStatement> addStatements,
			List<String> removeParticipants, List<Integer> removeStatementIndexes) {
		List<Participant> ps = new ArrayList<Participant>();
		for (Participant p : base.getParticipants()) {
			if (!removeParticipants.contains(p.getName())) {
				ps.add(p);
			}
		}
		ps.addAll(addParticipants);
		List<SeqStatement> ss = new ArrayList<SeqStatement>();
		for (int i = 0; i < base.getStatements().size(); i++) {
			if (!removeStatementIndexes.contains(i)) {
				ss.add(base.getStatements().get(i));
			}
		}
		ss.addAll(addStatements);
		return model(ps, ss);
	}

	/** 글자 하나당 10px, 줄 높이 20px */
	static final TextMeasurer FAKE = new TextMeasurer() {
		@Override
		public double width(String line) {
			return 10.0 * line.length();
		}

		@Override
		public double lineHeight() {
			return 20;
		}
	};

	/** additionalAttributes의 점을 절대 좌표로. result[i] = {x, y} */
	static double[][] absolutePoints(ElementSpec spec) {
		String[] parts = spec.getAdditionalAttributes().split(";");
		double[][] pts = new double[parts.length / 2][];
		for (int i = 0; i < pts.length; i++) {
			pts[i] = new double[] { spec.getBounds().getX() + Double.parseDouble(parts[2 * i]), spec.getBounds().getY() + Double.parseDouble(parts[2 * i + 1]) };
		}
		return pts;
	}
}
